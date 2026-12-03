package com.ssb.scheduler.domain.notification;

/**
 * 알림 종류. optional=false 인 종류는 알림 설정에서 끌 수 없다.
 */
public enum NotificationType {
    MEETUP_CREATED(true),    // 새 벙 등록 → 전체
    MEETUP_UPDATED(true),    // 벙 수정·방 번호 변경 → 확정 참여자
    MEETUP_CANCELED(true),   // 벙 삭제 → 확정 참여자
    MEETUP_APPLIED(true),    // 참여 신청 → 주최자
    MEETUP_APPROVED(true),   // 참여 승인 → 신청자(+주최자)
    MEETUP_REJECTED(true),   // 참여 거절 → 신청자(+주최자)
    OFFICIAL_JOINED(true),   // 공식일정 참여 등록 → 같은 날짜 참여자
    OFFICIAL_UPDATED(true),  // 공식일정 참여 시간·방 번호 수정 → 같은 날짜 참여자
    OFFICIAL_CANCELED(true), // 공식일정 참여 취소 → 같은 날짜 참여자
    BROADCAST(false);        // 관리자 공지 알림 → 전체 (끌 수 없음)

    private final boolean optional;

    NotificationType(boolean optional) {
        this.optional = optional;
    }

    public boolean isOptional() {
        return optional;
    }
}
