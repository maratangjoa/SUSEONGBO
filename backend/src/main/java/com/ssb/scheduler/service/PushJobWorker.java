package com.ssb.scheduler.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.meetup.Meetup;
import com.ssb.scheduler.domain.meetup.MeetupRepository;
import com.ssb.scheduler.domain.meetup.MeetupStatus;
import com.ssb.scheduler.domain.notification.AppNotification;
import com.ssb.scheduler.domain.notification.NotificationType;
import com.ssb.scheduler.domain.notification.PushJob;
import com.ssb.scheduler.domain.notification.PushJobRepository;
import com.ssb.scheduler.domain.notification.PushJobStatus;
import com.ssb.scheduler.domain.notification.PushSubscription;
import com.ssb.scheduler.domain.notification.PushSubscriptionRepository;

import tools.jackson.databind.ObjectMapper;

/**
 * 푸시 발송 일꾼: push_jobs 에서 보낼 차례인 작업을 꺼내 보내고 결과를 기록한다.
 *
 * 규칙
 * - 동시에 2대씩 보냄 (pushExecutor), 보내는 동안 DB 연결을 잡지 않음
 * - 재시도: 연결 실패·시간 초과·429·5xx 만. 1분 → 5분 → 15분 (최대 4번 시도). 403 같은 설정 오류는 바로 실패
 * - 벙 알림은 보내기 직전에 벙 상태 확인
 *   · 사라진(삭제)·취소된 벙, 완료된 벙(시작 2시간 뒤 = 자동 출석 기준)은 보내지 않음 (SKIPPED)
 *   · 재시도는 벙 시작 2시간 전까지만 (넘으면 FAIL). 첫 발송은 항상 시도
 *   · '벙 취소' 알림은 위 확인에서 제외 (취소 소식은 꼭 전달)
 * - 끝난 작업은 7일 뒤 자동 삭제 (매일 새벽 4시 30분)
 * - 서버가 보내는 도중 꺼져 PROCESSING 에 멈춘 작업은 5분 뒤 다시 보낼 차례로 되돌림
 */
@Component
public class PushJobWorker {

    private static final Logger log = LoggerFactory.getLogger(PushJobWorker.class);

    static final int BATCH = 20;
    static final int MAX_ATTEMPTS = 4;
    static final Duration[] RETRY_DELAYS = { Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(15) };
    static final Duration MEETUP_DONE_AFTER = Duration.ofHours(2);   // 시작 2시간 뒤 = 완료
    static final Duration RETRY_CUTOFF_BEFORE = Duration.ofHours(2); // 재시도는 시작 2시간 전까지
    static final Duration KEEP_FINISHED = Duration.ofDays(7);

    private final PushJobRepository jobRepository;
    private final PushSubscriptionRepository subscriptionRepository;
    private final MeetupRepository meetupRepository;
    private final PushSender sender;
    private final ObjectMapper objectMapper;
    private final Executor pushExecutor;
    private final TransactionTemplate tx;
    private final boolean auto;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public PushJobWorker(PushJobRepository jobRepository, PushSubscriptionRepository subscriptionRepository,
                         MeetupRepository meetupRepository, PushSender sender, ObjectMapper objectMapper,
                         @Qualifier("pushExecutor") Executor pushExecutor, PlatformTransactionManager txManager,
                         @Value("${app.push.worker.auto:true}") boolean auto) {
        this.jobRepository = jobRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.meetupRepository = meetupRepository;
        this.sender = sender;
        this.objectMapper = objectMapper;
        this.pushExecutor = pushExecutor;
        this.tx = new TransactionTemplate(txManager);
        this.auto = auto;
    }

    /** 알림이 저장(커밋)되면 바로 깨워서 보냄 */
    @Async("pushDispatcher")
    @TransactionalEventListener(fallbackExecution = true)
    public void onJobsCreated(PushJobsCreated event) {
        if (auto) {
            runOnce();
        }
    }

    /** 재시도 대기·서버 재시작 후 남은 작업을 30초마다 확인 */
    @Scheduled(initialDelay = 20_000, fixedDelay = 30_000)
    public void poll() {
        if (auto) {
            tx.executeWithoutResult(s -> jobRepository.recoverStuck(now().minusMinutes(5), now()));
            runOnce();
        }
    }

    /** 끝난 작업 7일 뒤 삭제 */
    @Scheduled(cron = "0 30 4 * * *", zone = "Asia/Seoul")
    public void cleanup() {
        if (auto) {
            purgeFinished();
        }
    }

    int purgeFinished() {
        Integer n = tx.execute(s -> jobRepository.deleteFinishedBefore(now().minus(KEEP_FINISHED)));
        if (n != null && n > 0) {
            log.info("끝난 푸시 작업 {}건 정리 (7일 지난 것)", n);
        }
        return n == null ? 0 : n;
    }

    /** 보낼 차례인 작업을 모두 처리 (동시에 한 번만 실행) */
    public void runOnce() {
        if (!sender.isEnabled() || !running.compareAndSet(false, true)) {
            return;
        }
        try {
            List<Task> batch;
            do {
                batch = claim();
                List<CompletableFuture<Void>> futures = new ArrayList<>();
                for (Task t : batch) {
                    futures.add(CompletableFuture.runAsync(() -> process(t), pushExecutor));
                }
                CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
            } while (batch.size() == BATCH);
        } catch (Exception e) {
            log.warn("푸시 일꾼 오류: {}", e.getMessage());
        } finally {
            running.set(false);
        }
    }

    /** 보낼 차례인 작업을 잡아서(PROCESSING) 보낼 내용을 꺼냄. DB 연결은 여기서만 짧게 사용 */
    private List<Task> claim() {
        List<Task> tasks = tx.execute(s -> {
            List<Long> ids = jobRepository.lockDue(now(), BATCH);
            if (ids.isEmpty()) {
                return List.<Task>of();
            }
            jobRepository.markProcessing(ids, now());
            List<Task> list = new ArrayList<>();
            for (PushJob j : jobRepository.findWithDetails(ids)) {
                AppNotification n = j.getNotification();
                PushSubscription sub = j.getSubscription();
                list.add(new Task(j.getId(), n.getType(), n.getTitle(), n.getBody(), n.getLink(), j.getMeetupId(),
                        j.getAttempts(), sub == null ? null : sub.getId(),
                        sub == null ? null : new PushSender.Target(sub.getEndpoint(), sub.getP256dh(), sub.getAuth())));
            }
            return list;
        });
        return tasks == null ? List.of() : tasks;
    }

    void process(Task t) {
        OffsetDateTime now = now();
        if (t.target() == null) {
            finish(t, PushJobStatus.SKIPPED, false, null, "기기 알림 해제됨", null);
            return;
        }
        // 1) 벙 상태 확인 (보내기 직전, 재시도 때도 매번)
        MeetupCheck check = checkMeetup(t, now);
        if (check.skip() != null) {
            finish(t, PushJobStatus.SKIPPED, false, null, check.skip(), null);
            return;
        }
        if (t.attempts() > 0 && check.retryCutoff() != null && now.isAfter(check.retryCutoff())) {
            finish(t, PushJobStatus.FAIL, false, null, "벙 시작 2시간 전이라 재시도 중단", null);
            return;
        }
        // 2) 보내기
        PushSender.Outcome o = sender.send(t.target(), payload(t));
        if (o.ok()) {
            finish(t, PushJobStatus.SUCCESS, true, o.codeText(), null, null);
        } else if (o.expired()) {
            finish(t, PushJobStatus.EXPIRED, true, o.codeText(), "기기 구독 만료", null);
            deleteSubscription(t.subscriptionId());
        } else if (o.retryable() && t.attempts() + 1 < MAX_ATTEMPTS) {
            OffsetDateTime next = nextAttempt(t.attempts(), o.retryAfterSeconds(), now);
            if (check.retryCutoff() != null && next.isAfter(check.retryCutoff())) {
                finish(t, PushJobStatus.FAIL, true, o.codeText(), "벙 시작 2시간 전이라 재시도 중단 · " + o.error(), null);
            } else {
                finish(t, PushJobStatus.PENDING, true, o.codeText(), o.error(), next);
            }
        } else {
            String why = o.retryable() ? "재시도 " + (MAX_ATTEMPTS - 1) + "번 모두 실패 · " : "";
            finish(t, PushJobStatus.FAIL, true, o.codeText(), why + o.error(), null);
        }
    }

    /** 다음 재시도 시각: 1분 → 5분 → 15분. 푸시 서버가 Retry-After 를 주면 그보다 늦게 (최대 15분) */
    static OffsetDateTime nextAttempt(int attemptsBefore, long retryAfterSeconds, OffsetDateTime now) {
        Duration delay = RETRY_DELAYS[Math.min(attemptsBefore, RETRY_DELAYS.length - 1)];
        Duration server = Duration.ofSeconds(Math.min(retryAfterSeconds, 15 * 60));
        return now.plus(server.compareTo(delay) > 0 ? server : delay);
    }

    private MeetupCheck checkMeetup(Task t, OffsetDateTime now) {
        // 벙과 관계없는 알림, 또는 '벙 취소' 알림은 확인하지 않음
        if (t.meetupId() == null || t.type() == NotificationType.MEETUP_CANCELED) {
            return new MeetupCheck(null, null);
        }
        Meetup m = meetupRepository.findById(t.meetupId()).orElse(null);
        if (m == null) {
            return new MeetupCheck("사라진 벙", null);
        }
        if (m.getStatus() == MeetupStatus.CANCELED) {
            return new MeetupCheck("취소된 벙", null);
        }
        OffsetDateTime start = LocalDateTime.of(m.getMeetupDate(), m.getStartTime()).atZone(Times.SEOUL).toOffsetDateTime();
        if (!now.isBefore(start.plus(MEETUP_DONE_AFTER))) {
            return new MeetupCheck("완료된 벙", null);
        }
        // '1시간 전' 알림은 2시간 전 규칙을 적용하면 재시도가 아예 안 되므로, 시작 전까지 재시도
        if (t.type() == NotificationType.MEETUP_REMINDER) {
            return new MeetupCheck(null, start);
        }
        return new MeetupCheck(null, start.minus(RETRY_CUTOFF_BEFORE));
    }

    private String payload(Task t) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("title", t.title());
        p.put("body", t.body() == null ? "" : t.body());
        p.put("link", t.link() == null ? "/" : t.link());
        return objectMapper.writeValueAsString(p);
    }

    private void finish(Task t, PushJobStatus status, boolean attempted, String code, String error, OffsetDateTime next) {
        tx.executeWithoutResult(s -> jobRepository.findById(t.jobId())
                .ifPresent(j -> j.record(status, attempted, code, error, next, now())));
        if (status == PushJobStatus.FAIL) {
            log.warn("푸시 실패 (작업 {}): {} {}", t.jobId(), code, error);
        }
    }

    private void deleteSubscription(Long subscriptionId) {
        try {
            tx.executeWithoutResult(s -> subscriptionRepository.deleteById(subscriptionId));
        } catch (Exception e) {
            log.warn("만료된 푸시 구독 정리 실패: {}", e.getMessage());
        }
    }

    private static OffsetDateTime now() {
        return OffsetDateTime.now(Times.SEOUL);
    }

    /** 보낼 작업 1건 (DB에서 꺼낸 값만 들고 다님) */
    record Task(Long jobId, NotificationType type, String title, String body, String link, Long meetupId,
                int attempts, Long subscriptionId, PushSender.Target target) {
    }

    /** skip: 보내지 않을 이유, retryCutoff: 이 시각이 지나면 재시도 안 함 */
    private record MeetupCheck(String skip, OffsetDateTime retryCutoff) {
    }

    /** 새 발송 작업이 생겼다는 신호 (알림 저장 트랜잭션이 커밋된 뒤 일꾼을 깨움) */
    public record PushJobsCreated() {
    }
}
