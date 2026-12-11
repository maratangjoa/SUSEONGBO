package com.ssb.scheduler.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.Security;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.bouncycastle.jce.interfaces.ECPrivateKey;
import org.bouncycastle.jce.interfaces.ECPublicKey;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import nl.martijndwars.webpush.Utils;

/**
 * 푸시 1건 발송 확인: 가짜 푸시 서버에 보내서
 * 성공(201)·만료(410)·재시도 가능(503 + Retry-After)·재시도 불가(403)·연결 실패를 구분하고,
 * 표준 암호화(aes128gcm)·VAPID 서명을 쓰는지 본다.
 */
class PushSenderTest {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

    static KeyPair ecKeyPair() throws Exception {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
        KeyPairGenerator g = KeyPairGenerator.getInstance("ECDH", BouncyCastleProvider.PROVIDER_NAME);
        g.initialize(new ECGenParameterSpec("prime256v1"));
        return g.generateKeyPair();
    }

    static String pub(KeyPair k) {
        return B64.encodeToString(Utils.encode((ECPublicKey) k.getPublic()));
    }

    static String priv(KeyPair k) {
        return B64.encodeToString(Utils.encode((ECPrivateKey) k.getPrivate()));
    }

    @Test
    void sendsAndClassifiesOutcomes() throws Exception {
        Map<String, String> encodings = new ConcurrentHashMap<>();
        Map<String, String> auths = new ConcurrentHashMap<>();
        Map<String, String> cryptoKeys = new ConcurrentHashMap<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        for (var e : Map.of("/ok", 201, "/gone", 410, "/busy", 503, "/denied", 403).entrySet()) {
            server.createContext(e.getKey(), ex -> {
                encodings.put(e.getKey(), String.valueOf(ex.getRequestHeaders().getFirst("Content-Encoding")));
                auths.put(e.getKey(), String.valueOf(ex.getRequestHeaders().getFirst("Authorization")));
                cryptoKeys.put(e.getKey(), String.valueOf(ex.getRequestHeaders().getFirst("Crypto-Key")));
                ex.getRequestBody().readAllBytes();
                if (e.getValue() == 503) {
                    ex.getResponseHeaders().add("Retry-After", "120");
                }
                byte[] body = e.getValue() == 403 ? "invalid JWT".getBytes() : new byte[0];
                ex.sendResponseHeaders(e.getValue(), body.length == 0 ? -1 : body.length);
                if (body.length > 0) {
                    ex.getResponseBody().write(body);
                }
                ex.close();
            });
        }
        server.start();
        try {
            KeyPair vapid = ecKeyPair();
            PushSender sender = new PushSender(pub(vapid), priv(vapid), "mailto:test@suseongbo.com");
            assertThat(sender.isEnabled()).isTrue();

            KeyPair client = ecKeyPair();
            byte[] auth = new byte[16];
            new SecureRandom().nextBytes(auth);
            String p256dh = pub(client);
            String a = B64.encodeToString(auth);
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            String payload = "{\"title\":\"테스트\"}";

            PushSender.Outcome ok = sender.send(new PushSender.Target(base + "/ok", p256dh, a), payload);
            PushSender.Outcome gone = sender.send(new PushSender.Target(base + "/gone", p256dh, a), payload);
            PushSender.Outcome busy = sender.send(new PushSender.Target(base + "/busy", p256dh, a), payload);
            PushSender.Outcome denied = sender.send(new PushSender.Target(base + "/denied", p256dh, a), payload);
            PushSender.Outcome closed = sender.send(new PushSender.Target("http://127.0.0.1:1/closed", p256dh, a), payload);

            assertThat(ok.ok()).isTrue();
            assertThat(gone.expired()).isTrue();
            assertThat(busy.retryable()).isTrue();
            assertThat(busy.retryAfterSeconds()).isEqualTo(120);
            assertThat(denied.retryable()).isFalse();
            assertThat(denied.error()).contains("invalid JWT");
            assertThat(closed.code()).isEqualTo(PushSender.Outcome.ERROR);
            assertThat(closed.retryable()).isTrue();

            assertThat(encodings.get("/ok")).isEqualTo("aes128gcm");
            assertThat(auths.get("/ok")).startsWith("vapid t=").contains(", k=");
            assertThat(cryptoKeys.get("/ok")).isEqualTo("null"); // 옛 방식 헤더는 보내지 않음
        } finally {
            server.stop(0);
        }
    }

    @Test
    void retrySchedule() {
        var now = java.time.OffsetDateTime.now();
        assertThat(PushJobWorker.nextAttempt(0, 0, now)).isEqualTo(now.plusMinutes(1));
        assertThat(PushJobWorker.nextAttempt(1, 0, now)).isEqualTo(now.plusMinutes(5));
        assertThat(PushJobWorker.nextAttempt(2, 0, now)).isEqualTo(now.plusMinutes(15));
        assertThat(PushJobWorker.nextAttempt(0, 180, now)).isEqualTo(now.plusMinutes(3)); // Retry-After 가 더 길면 그만큼
        assertThat(PushJobWorker.nextAttempt(0, 99999, now)).isEqualTo(now.plusMinutes(15)); // 최대 15분
        assertThat(NotificationService.meetupIdOf("/meetups/12")).isEqualTo(12L);
        assertThat(NotificationService.meetupIdOf("/meetups")).isNull();
        assertThat(NotificationService.meetupIdOf("/notices/3")).isNull();
    }
}
