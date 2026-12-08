package com.ssb.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.Security;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.apache.http.HttpResponse;
import org.bouncycastle.jce.interfaces.ECPrivateKey;
import org.bouncycastle.jce.interfaces.ECPublicKey;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import nl.martijndwars.webpush.Subscription;
import nl.martijndwars.webpush.Utils;

/**
 * web-push 라이브러리 업데이트 확인용.
 * PushSender 가 쓰는 방식 그대로 (VAPID 키 → PushService.send → 응답 코드 읽기) 로컬 가짜 푸시 서버에 보내 본다.
 * 410 을 돌려주면 PushSender 는 만료된 기기로 보고 구독을 지운다.
 */
class WebPushLibraryTest {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

    private static KeyPair ecKeyPair() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("ECDH", BouncyCastleProvider.PROVIDER_NAME);
        g.initialize(new ECGenParameterSpec("prime256v1"));
        return g.generateKeyPair();
    }

    @Test
    void sendsEncryptedPushAndReadsStatusCode() throws Exception {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
        // 가짜 푸시 서버: 요청을 받으면 410(만료) 응답
        AtomicInteger hits = new AtomicInteger();
        AtomicReference<String> encoding = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/push", ex -> {
            hits.incrementAndGet();
            encoding.set(ex.getRequestHeaders().getFirst("Content-Encoding"));
            ex.getRequestBody().readAllBytes();
            ex.sendResponseHeaders(410, -1);
            ex.close();
        });
        server.start();
        try {
            // 서버(VAPID) 키
            KeyPair vapid = ecKeyPair();
            String pub = B64.encodeToString(Utils.encode((ECPublicKey) vapid.getPublic()));
            String priv = B64.encodeToString(Utils.encode((ECPrivateKey) vapid.getPrivate()));
            PushService service = new PushService(pub, priv, "mailto:test@suseongbo.com");

            // 브라우저(구독) 키
            KeyPair client = ecKeyPair();
            byte[] auth = new byte[16];
            new SecureRandom().nextBytes(auth);
            String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/push";
            Subscription sub = new Subscription(endpoint, new Subscription.Keys(
                    B64.encodeToString(Utils.encode((ECPublicKey) client.getPublic())), B64.encodeToString(auth)));

            HttpResponse res = service.send(new Notification(sub, "{\"title\":\"테스트\"}"));

            assertThat(res.getStatusLine().getStatusCode()).isEqualTo(410);
            assertThat(hits.get()).isEqualTo(1);
            assertThat(encoding.get()).isNotBlank(); // 내용이 암호화되어 전송됨
        } finally {
            server.stop(0);
        }
    }
}
