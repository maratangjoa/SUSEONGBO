package com.ssb.scheduler.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.security.Security;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.notification.PushSubscription;
import com.ssb.scheduler.domain.notification.PushSubscriptionRepository;

import nl.martijndwars.webpush.HttpRequest;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.Urgency;
import tools.jackson.databind.ObjectMapper;

/**
 * 휴대폰·PC 푸시 발송 (Web Push 표준, VAPID 키 사용).
 * 키가 설정되지 않으면 아무것도 하지 않는다(알림함은 그대로 동작).
 *
 * 소형 서버(1 vCPU·1GB)를 위해
 * - 전용 백그라운드 스레드 1개에서 차례로 보냄 (사이트 요청 처리와 분리)
 * - DB 연결을 잡고 있지 않음 (구독 목록만 먼저 읽고, 보내는 동안은 DB를 쓰지 않음)
 * - HTTP 클라이언트 1개를 계속 재사용, 연결 5초 · 응답 10초 제한 (멈춘 푸시 서버 때문에 기다리지 않음)
 * - 결과(성공·만료·실패 코드)를 남겨 관리자 화면에서 확인
 */
@Component
public class PushSender {

    private static final Logger log = LoggerFactory.getLogger(PushSender.class);

    private final PushSubscriptionRepository subscriptionRepository;
    private final ObjectMapper objectMapper;
    private final VapidRequestBuilder builder;
    private final String publicKey;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .version(HttpClient.Version.HTTP_1_1)
            .build();
    private final AtomicReference<PushResult> last = new AtomicReference<>();

    public PushSender(PushSubscriptionRepository subscriptionRepository, ObjectMapper objectMapper,
                      @Value("${app.push.public-key}") String publicKey,
                      @Value("${app.push.private-key}") String privateKey,
                      @Value("${app.push.subject}") String subject) {
        this.subscriptionRepository = subscriptionRepository;
        this.objectMapper = objectMapper;
        this.publicKey = publicKey;
        this.builder = createBuilder(publicKey, privateKey, subject);
    }

    private static VapidRequestBuilder createBuilder(String publicKey, String privateKey, String subject) {
        if (publicKey == null || publicKey.isBlank() || privateKey == null || privateKey.isBlank()) {
            log.info("VAPID 키가 없어 휴대폰 푸시는 꺼져 있습니다. (알림함은 정상 동작)");
            return null;
        }
        try {
            if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
                Security.addProvider(new BouncyCastleProvider());
            }
            return new VapidRequestBuilder(publicKey, privateKey, subject);
        } catch (Exception e) {
            log.error("VAPID 키가 올바르지 않아 푸시를 끕니다.", e);
            return null;
        }
    }

    public boolean isEnabled() {
        return builder != null;
    }

    public String getPublicKey() {
        return isEnabled() ? publicKey : null;
    }

    /** 마지막 발송 결과 (없으면 null) */
    public PushResult lastResult() {
        return last.get();
    }

    /** DB 저장이 끝난(커밋된) 뒤 전용 스레드에서 발송 */
    @Async("pushExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    public void onPush(PushEvent event) {
        if (!isEnabled()) {
            return;
        }
        String payload;
        try {
            payload = objectMapper.writeValueAsString(Map.of(
                    "title", event.title(),
                    "body", event.body() == null ? "" : event.body(),
                    "link", event.link() == null ? "/" : event.link()));
        } catch (Exception e) {
            return;
        }
        // 구독 목록만 먼저 읽고(짧은 조회), 보내는 동안은 DB 연결을 잡지 않음
        List<Target> targets = subscriptionRepository.findByMemberIds(event.memberIds()).stream()
                .map(s -> new Target(s.getEndpoint(), s.getP256dh(), s.getAuth()))
                .toList();
        send(event.title(), payload, targets);
    }

    /** 실제 발송 (테스트에서도 사용) */
    PushResult send(String title, String payload, List<Target> targets) {
        long started = System.currentTimeMillis();
        int ok = 0;
        int failed = 0;
        List<String> expired = new ArrayList<>();
        Map<String, Integer> failCodes = new LinkedHashMap<>();
        String sample = null;
        for (Target t : targets) {
            try {
                HttpRequest req = builder.build(new Notification(t.endpoint(), t.p256dh(), t.auth(), payload, Urgency.HIGH));
                java.net.http.HttpRequest.Builder b = java.net.http.HttpRequest.newBuilder(URI.create(req.getUrl()))
                        .timeout(Duration.ofSeconds(10))
                        .POST(BodyPublishers.ofByteArray(req.getBody() == null ? new byte[0] : req.getBody()));
                req.getHeaders().forEach(b::header);
                java.net.http.HttpResponse<String> res = http.send(b.build(), BodyHandlers.ofString());
                int code = res.statusCode();
                if (code >= 200 && code < 300) {
                    ok++;
                } else if (code == 404 || code == 410) {
                    expired.add(t.endpoint()); // 앱을 지웠거나 알림을 끈 기기
                } else {
                    failed++;
                    failCodes.merge(String.valueOf(code), 1, Integer::sum);
                    if (sample == null) {
                        sample = code + " " + host(t.endpoint()) + " " + trim(res.body());
                    }
                }
            } catch (Exception e) {
                failed++;
                failCodes.merge("오류", 1, Integer::sum);
                if (sample == null) {
                    sample = host(t.endpoint()) + " " + e.getClass().getSimpleName() + ": " + trim(e.getMessage());
                }
            }
        }
        if (!expired.isEmpty()) {
            try {
                subscriptionRepository.deleteByEndpointIn(expired);
            } catch (Exception e) {
                log.warn("만료된 푸시 구독 정리 실패: {}", e.getMessage());
            }
        }
        long millis = System.currentTimeMillis() - started;
        PushResult result = new PushResult(OffsetDateTime.now(Times.SEOUL), title, targets.size(), ok, expired.size(),
                failed, millis, failCodes, sample);
        last.set(result);
        if (failed > 0) {
            log.warn("푸시 발송: 기기 {}대 중 성공 {}, 만료 {}, 실패 {} {} ({}ms) 예: {}",
                    targets.size(), ok, expired.size(), failed, failCodes, millis, sample);
        } else {
            log.info("푸시 발송: 기기 {}대 중 성공 {}, 만료 {} ({}ms)", targets.size(), ok, expired.size(), millis);
        }
        return result;
    }

    private static String host(String endpoint) {
        try {
            return URI.create(endpoint).getHost();
        } catch (Exception e) {
            return "?";
        }
    }

    private static String trim(String s) {
        if (s == null) {
            return "";
        }
        String one = s.replaceAll("\\s+", " ").trim();
        return one.length() > 150 ? one.substring(0, 150) + "…" : one;
    }

    /** 보낼 기기 (구독 주소 + 브라우저 공개키 + 인증값) */
    record Target(String endpoint, String p256dh, String auth) {
    }
}
