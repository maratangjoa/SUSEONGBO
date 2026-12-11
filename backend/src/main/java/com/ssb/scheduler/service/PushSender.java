package com.ssb.scheduler.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.net.http.HttpTimeoutException;
import java.security.Security;
import java.time.Duration;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import nl.martijndwars.webpush.HttpRequest;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.Urgency;

/**
 * 휴대폰·PC 푸시 1건 보내기 (Web Push 표준: VAPID 서명 + aes128gcm 암호화).
 * 키가 설정되지 않으면 꺼짐(알림함은 그대로 동작).
 * 언제·누구에게 보낼지, 재시도는 PushJobWorker 가 정함.
 *
 * - HTTP 클라이언트 1개를 계속 재사용 (보낼 때마다 새로 만들지 않음)
 * - 연결 5초 · 응답 10초 제한 (멈춘 푸시 서버 때문에 기다리지 않음)
 */
@Component
public class PushSender {

    private static final Logger log = LoggerFactory.getLogger(PushSender.class);

    private final VapidRequestBuilder builder;
    private final String publicKey;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .version(HttpClient.Version.HTTP_1_1)
            .build();

    public PushSender(@Value("${app.push.public-key}") String publicKey,
                      @Value("${app.push.private-key}") String privateKey,
                      @Value("${app.push.subject}") String subject) {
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

    /** 기기 1대에 보내고 결과를 돌려줌 (예외를 던지지 않음) */
    public Outcome send(Target t, String payload) {
        try {
            HttpRequest req = builder.build(new Notification(t.endpoint(), t.p256dh(), t.auth(), payload, Urgency.HIGH));
            java.net.http.HttpRequest.Builder b = java.net.http.HttpRequest.newBuilder(URI.create(req.getUrl()))
                    .timeout(Duration.ofSeconds(10))
                    .POST(BodyPublishers.ofByteArray(req.getBody() == null ? new byte[0] : req.getBody()));
            req.getHeaders().forEach(b::header);
            java.net.http.HttpResponse<String> res = http.send(b.build(), BodyHandlers.ofString());
            long retryAfter = res.headers().firstValue("Retry-After").map(PushSender::seconds).orElse(0L);
            return new Outcome(res.statusCode(), retryAfter, res.statusCode() < 300 ? null : host(t.endpoint()) + " " + trim(res.body()));
        } catch (HttpTimeoutException e) {
            return new Outcome(Outcome.TIMEOUT, 0, host(t.endpoint()) + " 응답 시간 초과");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Outcome(Outcome.ERROR, 0, "중단됨");
        } catch (Exception e) {
            return new Outcome(Outcome.ERROR, 0, host(t.endpoint()) + " " + e.getClass().getSimpleName() + ": " + trim(e.getMessage()));
        }
    }

    private static long seconds(String v) {
        try {
            return Long.parseLong(v.trim());
        } catch (NumberFormatException e) {
            return 0; // 날짜 형식 Retry-After 는 무시 (기본 재시도 간격 사용)
        }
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
    public record Target(String endpoint, String p256dh, String auth) {
    }

    /**
     * 발송 결과. code: HTTP 응답 코드, 연결 실패는 ERROR(-1), 시간 초과는 TIMEOUT(-2)
     * retryAfterSeconds: 푸시 서버가 알려준 '몇 초 뒤 다시' (없으면 0)
     */
    public record Outcome(int code, long retryAfterSeconds, String error) {
        public static final int ERROR = -1;
        public static final int TIMEOUT = -2;

        public boolean ok() {
            return code >= 200 && code < 300;
        }

        /** 앱을 지웠거나 알림을 끈 기기 */
        public boolean expired() {
            return code == 404 || code == 410;
        }

        /** 잠시 뒤 다시 보내면 될 수 있는 오류 (연결 실패·시간 초과·429·5xx) */
        public boolean retryable() {
            return code == ERROR || code == TIMEOUT || code == 429 || code >= 500;
        }

        public String codeText() {
            return code == ERROR ? "ERROR" : code == TIMEOUT ? "TIMEOUT" : String.valueOf(code);
        }
    }
}
