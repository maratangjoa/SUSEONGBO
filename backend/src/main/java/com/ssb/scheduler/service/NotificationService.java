package com.ssb.scheduler.service;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.member.MemberStatus;
import com.ssb.scheduler.domain.notification.AppNotification;
import com.ssb.scheduler.domain.notification.AppNotificationRepository;
import com.ssb.scheduler.domain.notification.NotificationType;
import com.ssb.scheduler.web.dto.NotificationDtos.NotificationItem;

import lombok.RequiredArgsConstructor;

/**
 * 알림 생성·조회.
 * 알림함(DB)에는 같은 트랜잭션에서 저장하고, 휴대폰 푸시는 커밋 후 비동기로 보낸다(PushSender).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class NotificationService {

    private static final int PAGE_SIZE = 50;

    private final AppNotificationRepository notificationRepository;
    private final MemberRepository memberRepository;
    private final ApplicationEventPublisher events;

    /** 여러 회원에게 알림. exceptId(보통 행동한 본인)는 제외 */
    public void notify(Collection<Long> memberIds, Long exceptId, NotificationType type,
                       String title, String body, String link) {
        List<Long> targets = memberIds.stream()
                .filter(Objects::nonNull)
                .filter(id -> !id.equals(exceptId))
                .distinct()
                .toList();
        if (targets.isEmpty()) {
            return;
        }
        notificationRepository.saveAll(targets.stream()
                .map(id -> new AppNotification(memberRepository.getReferenceById(id), type, title, body, link))
                .toList());
        events.publishEvent(new PushEvent(targets, title, body, link));
    }

    public void notifyOne(Long memberId, NotificationType type, String title, String body, String link) {
        notify(List.of(memberId), null, type, title, body, link);
    }

    /** 활동 중인 전체 회원 */
    public void notifyAllActive(Long exceptId, NotificationType type, String title, String body, String link) {
        notify(memberRepository.findIdsByStatus(MemberStatus.ACTIVE), exceptId, type, title, body, link);
    }

    @Transactional(readOnly = true)
    public List<NotificationItem> list(Long memberId) {
        return notificationRepository.findByMemberIdOrderByCreatedAtDesc(memberId, PageRequest.of(0, PAGE_SIZE))
                .stream().map(NotificationItem::of).toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long memberId) {
        return notificationRepository.countByMemberIdAndReadAtIsNull(memberId);
    }

    public void markRead(Long memberId, Long id) {
        AppNotification n = notificationRepository.findById(id)
                .filter(x -> x.getMember().getId().equals(memberId))
                .orElseThrow(() -> ApiException.notFound("알림을 찾을 수 없습니다."));
        n.markRead();
    }

    public void markAllRead(Long memberId) {
        notificationRepository.markAllRead(memberId, OffsetDateTime.now());
    }
}
