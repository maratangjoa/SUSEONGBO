package com.ssb.scheduler.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    public void subscribe(Long memberId, SubscribeRequest req, String userAgent) {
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
