package com.ssb.scheduler.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.security.KeyPair;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.notification.NotificationType;
import com.ssb.scheduler.domain.notification.PushSubscription;
import com.ssb.scheduler.domain.notification.PushSubscriptionRepository;
import com.sun.net.httpserver.HttpServer;

/**
 * 푸시 발송 대기열(push_jobs) 확인
 * - 성공·만료·재시도(1분 뒤)·재시도 불가 실패 / 재시도 시각이 되면 다시 보냄
 * - 벙: 사라진·완료된 벙은 건너뜀, 재시도는 시작 2시간 전까지만, '벙 취소' 알림은 예외
 * - 끝난 작업 7일 뒤 정리
 */
@SpringBootTest(properties = {
        "app.jwt.secret=test-secret-key-for-ci-only-0123456789-abcdefghij",
        "app.mail.enabled=false",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=file:../db/schema.sql",
        "app.push.worker.auto=false", // 테스트에서는 runOnce() 를 직접 부름
})
class PushJobWorkerTest {

    static HttpServer server;
    static String base;
    static final AtomicInteger busyStatus = new AtomicInteger(503);

    @DynamicPropertySource
    static void vapid(DynamicPropertyRegistry r) throws Exception {
        KeyPair k = PushSenderTest.ecKeyPair();
        r.add("app.push.public-key", () -> PushSenderTest.pub(k));
        r.add("app.push.private-key", () -> PushSenderTest.priv(k));
        r.add("app.push.subject", () -> "mailto:test@suseongbo.com");
    }

    @BeforeAll
    static void startPushServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        Map<String, Integer> fixed = Map.of("/ok", 201, "/gone", 410, "/denied", 403);
        server.createContext("/", ex -> {
            ex.getRequestBody().readAllBytes();
            String p = ex.getRequestURI().getPath();
            int code = p.startsWith("/busy") ? busyStatus.get()
                    : fixed.entrySet().stream().filter(e -> p.startsWith(e.getKey())).map(Map.Entry::getValue).findFirst().orElse(404);
            ex.sendResponseHeaders(code, -1);
            ex.close();
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    @Autowired NotificationService notificationService;
    @Autowired PushJobWorker worker;
    @Autowired MemberRepository memberRepository;
    @Autowired PushSubscriptionRepository subscriptionRepository;
    @Autowired JdbcTemplate jdbc;

    @Test
    void sendRetryAndMeetupRules() {
        Member a = member();
        Member b = member();
        Member c = member();
        device(a, "/ok");
        long goneSub = device(a, "/gone");
        device(b, "/busy");
        device(c, "/denied");

        // 1) 전체 알림: 4대
        notificationService.notify(List.of(a.getId(), b.getId(), c.getId()), null, NotificationType.BROADCAST, "📣 테스트", "내용", "/notifications");
        worker.runOnce();
        assertThat(job(a, "/ok")).containsEntry("status", "SUCCESS");
        assertThat(jobByEndpointGone(goneSub)).containsEntry("status", "EXPIRED");
        assertThat(subscriptionRepository.existsById(goneSub)).isFalse(); // 만료 기기 삭제
        Map<String, Object> busy = job(b, "/busy");
        assertThat(busy).containsEntry("status", "PENDING");
        assertThat(((Number) busy.get("attempts")).intValue()).isEqualTo(1);
        OffsetDateTime next = ((java.sql.Timestamp) busy.get("next_attempt_at")).toInstant().atOffset(java.time.ZoneOffset.UTC);
        assertThat(next).isBetween(OffsetDateTime.now().plusSeconds(50), OffsetDateTime.now().plusSeconds(70)); // 1분 뒤
        Map<String, Object> denied = job(c, "/denied");
        assertThat(denied).containsEntry("status", "FAIL").containsEntry("last_code", "403"); // 재시도 안 함

        // 2) 재시도 시각이 되면 다시 보냄 → 이번엔 성공
        busyStatus.set(201);
        jdbc.update("update push_jobs set next_attempt_at = now() - interval '1 second' where status = 'PENDING'");
        worker.runOnce();
        Map<String, Object> busyAgain = job(b, "/busy");
        assertThat(busyAgain).containsEntry("status", "SUCCESS");
        assertThat(((Number) busyAgain.get("attempts")).intValue()).isEqualTo(2);
        busyStatus.set(503);
        clearJobs();

        // 3) 완료된 벙(시작 3시간 전) → 건너뜀
        long done = meetup(LocalDateTime.now(Times.SEOUL).minusHours(3), "OPEN");
        notificationService.notify(List.of(a.getId()), null, NotificationType.MEETUP_UPDATED, "✏️ 수정", "x", "/meetups/" + done);
        // 4) 사라진 벙 → 건너뜀
        notificationService.notify(List.of(a.getId()), null, NotificationType.MEETUP_UPDATED, "✏️ 수정", "x", "/meetups/987654321");
        worker.runOnce();
        assertThat(statuses(a)).containsOnly("SKIPPED");
        assertThat(jdbc.queryForList("select last_error from push_jobs where status = 'SKIPPED'", String.class))
                .contains("완료된 벙", "사라진 벙");
        clearJobs();

        // 5) '벙 취소' 알림은 예외 → 보냄
        notificationService.notify(List.of(a.getId()), null, NotificationType.MEETUP_CANCELED, "🚫 취소", "x", "/meetups/987654321");
        worker.runOnce();
        assertThat(statuses(a)).containsOnly("SUCCESS");
        clearJobs();

        // 6) 1시간 뒤 시작하는 벙: 첫 발송은 하지만(503), 재시도는 시작 2시간 전이 지났으므로 중단
        long soon = meetup(LocalDateTime.now(Times.SEOUL).plusHours(1), "OPEN");
        notificationService.notify(List.of(b.getId()), null, NotificationType.MEETUP_UPDATED, "✏️ 수정", "x", "/meetups/" + soon);
        worker.runOnce();
        Map<String, Object> cut = job(b, "/busy");
        assertThat(cut).as("작업: %s / 벙: %s / DB now: %s", cut,
                jdbc.queryForMap("select * from meetups where id = ?", soon),
                jdbc.queryForObject("select now()::text", String.class)).containsEntry("status", "FAIL");
        assertThat((String) cut.get("last_error")).contains("재시도 중단");
        assertThat(((Number) cut.get("attempts")).intValue()).isEqualTo(1);

        // 7) 내일 벙: 실패하면 재시도 대기
        clearJobs();
        long tomorrow = meetup(LocalDateTime.now(Times.SEOUL).plusDays(1), "OPEN");
        notificationService.notify(List.of(b.getId()), null, NotificationType.MEETUP_UPDATED, "✏️ 수정", "x", "/meetups/" + tomorrow);
        worker.runOnce();
        assertThat(job(b, "/busy")).containsEntry("status", "PENDING");

        // 8) 끝난 작업 7일 뒤 정리 (대기 중인 작업은 남김)
        notificationService.notify(List.of(a.getId()), null, NotificationType.BROADCAST, "📣 정리", "x", "/notifications");
        worker.runOnce();
        jdbc.update("update push_jobs set updated_at = now() - interval '8 days'");
        assertThat(worker.purgeFinished()).isGreaterThanOrEqualTo(1);
        assertThat(statuses(a)).isEmpty();
        assertThat(job(b, "/busy")).containsEntry("status", "PENDING");
    }

    private Member member() {
        String id = "p" + UUID.randomUUID().toString().replace("-", "").substring(0, 7);
        Member m = new Member(id + "@suseongbo-test.com", "x", id, (short) 1995, "M", null);
        m.approve();
        return memberRepository.save(m);
    }

    private long device(Member m, String path) {
        try {
            KeyPair k = PushSenderTest.ecKeyPair();
            byte[] auth = new byte[16];
            new SecureRandom().nextBytes(auth);
            return subscriptionRepository.save(new PushSubscription(m, base + path + "/" + UUID.randomUUID(),
                    PushSenderTest.pub(k), Base64.getUrlEncoder().withoutPadding().encodeToString(auth), "test")).getId();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private long meetup(LocalDateTime start, String status) {
        LocalDateTime s = start.truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime end = s.plusHours(1).toLocalDate().equals(s.toLocalDate()) ? s.plusHours(1) : s.withHour(23).withMinute(59);
        return jdbc.queryForObject("insert into meetups (category, title, meetup_date, start_time, end_time, capacity, status) "
                + "values ('ETC', '테스트 벙', ?, ?, ?, 4, ?) returning id", Long.class,
                s.toLocalDate(), s.toLocalTime(), end.toLocalTime(), status);
    }

    private Map<String, Object> job(Member m, String path) {
        return jdbc.queryForMap("select j.* from push_jobs j join notifications n on n.id = j.notification_id "
                + "join push_subscriptions s on s.id = j.subscription_id where n.member_id = ? and s.endpoint like ? "
                + "order by j.id desc limit 1", m.getId(), base + path + "%");
    }

    private Map<String, Object> jobByEndpointGone(long subId) {
        // 만료로 구독이 지워지면 subscription_id 가 NULL 이 됨
        return jdbc.queryForMap("select * from push_jobs where status = 'EXPIRED' order by id desc limit 1");
    }

    private List<String> statuses(Member m) {
        return jdbc.queryForList("select j.status from push_jobs j join notifications n on n.id = j.notification_id "
                + "where n.member_id = ?", String.class, m.getId());
    }

    private void clearJobs() {
        jdbc.update("delete from push_jobs");
    }
}
