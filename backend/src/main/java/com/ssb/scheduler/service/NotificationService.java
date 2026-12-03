package com.ssb.scheduler.service;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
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
import com.ssb.scheduler.domain.notification.NotificationSetting;
import com.ssb.scheduler.domain.notification.NotificationSettingRepository;
import com.ssb.scheduler.domain.notification.NotificationType;
import com.ssb.scheduler.web.dto.NotificationDtos.NotificationItem;
import com.ssb.scheduler.web.dto.NotificationDtos.SettingItem;

import lombok.RequiredArgsConstructor;

/**
 * 알림 생성·조회.
 * 알림함(DB)에는 같은 트랜잭션에서 저장하고, 휴대폰 푸시는 커밋 후 비동기로 보낸다(PushSender).
 * 회원이 알림 설정에서 끈 종류는 알림함·푸시 모두 보내지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class NotificationService {

    private static final int PAGE_SIZE = 50;

    private final AppNotificationRepository notificationRepository;
    private final MemberRepository memberRepository;
    private final NotificationSettingRepository settingRepository;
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
        if (type.isOptional()) {
            Set<Long> off = new HashSet<>(settingRepository.findDisabledMemberIds(type, targets));
            targets = targets.stream().filter(id -> !off.contains(id)).toList();
            if (targets.isEmpty()) {
                return;
            }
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

    /** 끌 수 있는 알림 종류별 현재 설정 (행이 없으면 ON) */
    @Transactional(readOnly = true)
    public List<SettingItem> settings(Long memberId) {
        Map<NotificationType, Boolean> saved = settingRepository.findByMemberId(memberId).stream()
                .collect(Collectors.toMap(NotificationSetting::getType, NotificationSetting::isEnabled));
        return Arrays.stream(NotificationType.values())
                .filter(NotificationType::isOptional)
                .map(t -> new SettingItem(t, saved.getOrDefault(t, true)))
                .toList();
    }

    public List<SettingItem> changeSetting(Long memberId, NotificationType type, boolean enabled) {
        if (!type.isOptional()) {
            throw ApiException.badRequest("공지 알림은 끌 수 없습니다.");
        }
        settingRepository.findByMemberIdAndType(memberId, type)
                .ifPresentOrElse(s -> s.change(enabled),
                        () -> settingRepository.save(
                                new NotificationSetting(memberRepository.getReferenceById(memberId), type, enabled)));
        return settings(memberId);
    }
}
