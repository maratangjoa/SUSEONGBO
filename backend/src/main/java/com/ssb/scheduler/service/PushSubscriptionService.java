package com.ssb.scheduler.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.notification.PushSubscription;
import com.ssb.scheduler.domain.notification.PushSubscriptionRepository;
import com.ssb.scheduler.web.dto.NotificationDtos.SubscribeRequest;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class PushSubscriptionService {

    private final PushSubscriptionRepository repository;
    private final MemberRepository memberRepository;

    /** 같은 기기(endpoint)면 소유자·키만 갱신 */
    /**
     * 실제 브라우저 푸시 서버만 허용.
     * 아무 주소나 받으면 우리 서버가 그 주소로 요청을 보내게 되어
     * 내부망(AWS 메타데이터 169.254.169.254 등)을 공격하는 통로가 될 수 있다(SSRF).
     */
    private static final List<String> PUSH_HOSTS = List.of(
            "fcm.googleapis.com",                 // 크롬·엣지(안드로이드)·삼성 인터넷
            "updates.push.services.mozilla.com",  // 파이어폭스
            "push.services.mozilla.com",
            "web.push.apple.com",                 // 사파리(아이폰·맥)
            ".push.apple.com",
            ".notify.windows.com");               // 엣지(윈도우)

    static void validateEndpoint(String endpoint) {
        java.net.URI uri;
        try {
            uri = java.net.URI.create(endpoint);
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("푸시 주소가 올바르지 않습니다.");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
        boolean ok = "https".equals(uri.getScheme()) && uri.getUserInfo() == null
                && (uri.getPort() == -1 || uri.getPort() == 443)
                && PUSH_HOSTS.stream().anyMatch(h -> h.startsWith(".") ? host.endsWith(h) : host.equals(h));
        if (!ok) {
            throw ApiException.badRequest("지원하지 않는 푸시 주소입니다.");
        }
    }

    public void subscribe(Long memberId, SubscribeRequest req, String userAgent) {
        validateEndpoint(req.endpoint());
        Member member = memberRepository.getReferenceById(memberId);
        repository.findByEndpoint(req.endpoint()).ifPresentOrElse(
                s -> s.update(member, req.keys().p256dh(), req.keys().auth(), userAgent),
                () -> repository.save(new PushSubscription(member, req.endpoint(), req.keys().p256dh(),
                        req.keys().auth(), userAgent)));
    }

    /** 내 기기 구독만 해제할 수 있음 */
    public void unsubscribe(Long memberId, String endpoint) {
        repository.findByEndpoint(endpoint)
                .filter(s -> s.getMember().getId().equals(memberId))
                .ifPresent(repository::delete);
    }

    @Transactional(readOnly = true)
    public long countDevices(Long memberId) {
        return repository.countByMemberId(memberId);
    }
}
