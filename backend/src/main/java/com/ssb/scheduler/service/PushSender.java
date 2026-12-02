package com.ssb.scheduler.service;

import java.security.Security;
import java.util.List;
import java.util.Map;

import org.apache.http.HttpResponse;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssb.scheduler.domain.notification.PushSubscription;
import com.ssb.scheduler.domain.notification.PushSubscriptionRepository;

import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import nl.martijndwars.webpush.Subscription;

/**
 * 휴대폰·PC 푸시 발송 (Web Push 표준, VAPID 키 사용).
 * 키가 설정되지 않으면 아무것도 하지 않는다(알림함은 그대로 동작).
 */
@Component
public class PushSender {

    private static final Logger log = LoggerFactory.getLogger(PushSender.class);

    private final PushSubscriptionRepository subscriptionRepository;
    private final ObjectMapper objectMapper;
    private final PushService pushService;
    private final String publicKey;

    public PushSender(PushSubscriptionRepository subscriptionRepository, ObjectMapper objectMapper,
                      @Value("${app.push.public-key}") String publicKey,
                      @Value("${app.push.private-key}") String privateKey,
                      @Value("${app.push.subject}") String subject) {
        this.subscriptionRepository = subscriptionRepository;
        this.objectMapper = objectMapper;
        this.publicKey = publicKey;
        this.pushService = createService(publicKey, privateKey, subject);
    }

    private static PushService createService(String publicKey, String privateKey, String subject) {
        if (publicKey == null || publicKey.isBlank() || privateKey == null || privateKey.isBlank()) {
            log.info("VAPID 키가 없어 휴대폰 푸시는 꺼져 있습니다. (알림함은 정상 동작)");
            return null;
        }
        try {
            if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
                Security.addProvider(new BouncyCastleProvider());
            }
            return new PushService(publicKey, privateKey, subject);
        } catch (Exception e) {
            log.error("VAPID 키가 올바르지 않아 푸시를 끕니다.", e);
            return null;
        }
    }

    public boolean isEnabled() {
        return pushService != null;
    }

    public String getPublicKey() {
        return isEnabled() ? publicKey : null;
    }

    @Async
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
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
        List<PushSubscription> subs = subscriptionRepository.findByMemberIds(event.memberIds());
        for (PushSubscription s : subs) {
            try {
                Subscription target = new Subscription(s.getEndpoint(), new Subscription.Keys(s.getP256dh(), s.getAuth()));
                HttpResponse res = pushService.send(new Notification(target, payload));
                int code = res.getStatusLine().getStatusCode();
                if (code == 404 || code == 410) {
                    subscriptionRepository.deleteByEndpoint(s.getEndpoint()); // 만료된 기기
                }
            } catch (Exception e) {
                log.warn("푸시 발송 실패 (member={}): {}", s.getMember().getId(), e.getMessage());
            }
        }
    }
}
