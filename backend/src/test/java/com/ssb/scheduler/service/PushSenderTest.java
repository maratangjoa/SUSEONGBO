package com.ssb.scheduler.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.net.InetSocketAddress;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.Security;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.bouncycastle.jce.interfaces.ECPrivateKey;
import org.bouncycastle.jce.interfaces.ECPublicKey;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.Test;

import com.ssb.scheduler.domain.notification.PushSubscriptionRepository;
import com.sun.net.httpserver.HttpServer;

import nl.martijndwars.webpush.Utils;
import tools.jackson.databind.json.JsonMapper;

/**
 * 푸시 발송 확인: 가짜 푸시 서버에 보내서
 * 성공(201)·만료(410)·실패(403)·연결 안 됨을 구분하고, 표준 암호화(aes128gcm)·VAPID 서명을 쓰는지 본다.
 */
class PushSenderTest {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

    private static KeyPair ecKeyPair() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("ECDH", BouncyCastleProvider.PROVIDER_NAME);
        g.initialize(new ECGenParameterSpec("prime256v1"));
        return g.generateKeyPair();
    }

    @Test
    void sendsAndCountsResults() throws Exception {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
        Map<String, String> encodings = new ConcurrentHashMap<>();
        Map<String, String> auths = new ConcurrentHashMap<>();
        Map<String, String> cryptoKeys = new ConcurrentHashMap<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        for (var e : Map.of("/ok", 201, "/gone", 410, "/denied", 403).entrySet()) {
            server.createContext(e.getKey(), ex -> {
                encodings.put(e.getKey(), String.valueOf(ex.getRequestHeaders().getFirst("Content-Encoding")));
                auths.put(e.getKey(), String.valueOf(ex.getRequestHeaders().getFirst("Authorization")));
                cryptoKeys.put(e.getKey(), String.valueOf(ex.getRequestHeaders().getFirst("Crypto-Key")));
                ex.getRequestBody().readAllBytes();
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
            String pub = B64.encodeToString(Utils.encode((ECPublicKey) vapid.getPublic()));
            String priv = B64.encodeToString(Utils.encode((ECPrivateKey) vapid.getPrivate()));
            PushSubscriptionRepository repo = mock(PushSubscriptionRepository.class);
            PushSender sender = new PushSender(repo, JsonMapper.builder().build(), pub, priv, "mailto:test@suseongbo.com");
            assertThat(sender.isEnabled()).isTrue();

            KeyPair client = ecKeyPair();
            byte[] auth = new byte[16];
            new SecureRandom().nextBytes(auth);
            String p256dh = B64.encodeToString(Utils.encode((ECPublicKey) client.getPublic()));
            String a = B64.encodeToString(auth);
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            List<PushSender.Target> targets = List.of(
                    new PushSender.Target(base + "/ok", p256dh, a),
                    new PushSender.Target(base + "/gone", p256dh, a),
                    new PushSender.Target(base + "/denied", p256dh, a),
                    new PushSender.Target("http://127.0.0.1:1/closed", p256dh, a)); // 연결 안 됨

            PushResult r = sender.send("테스트", "{\"title\":\"테스트\"}", targets);

            assertThat(r.devices()).isEqualTo(4);
            assertThat(r.ok()).isEqualTo(1);
            assertThat(r.expired()).isEqualTo(1);
            assertThat(r.failed()).isEqualTo(2);
            assertThat(r.failCodes()).containsEntry("403", 1).containsEntry("오류", 1);
            assertThat(r.sample()).contains("403").contains("invalid JWT");
            assertThat(encodings.get("/ok")).isEqualTo("aes128gcm");
            assertThat(auths.get("/ok")).startsWith("vapid t=").contains(", k=");
            assertThat(cryptoKeys.get("/ok")).isEqualTo("null"); // 옛 방식 헤더는 보내지 않음
            assertThat(sender.lastResult()).isEqualTo(r);
            verify(repo).deleteByEndpointIn(anyCollection()); // 만료 기기 정리
        } finally {
            server.stop(0);
        }
    }
}
