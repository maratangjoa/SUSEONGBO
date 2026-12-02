package com.ssb.scheduler.domain.notification;

public enum NotificationType {
    MEETUP_CREATED,   // 새 개별 일정(벙) 등록 → 전체
    MEETUP_UPDATED,   // 벙 수정 → 확정 참여자
    MEETUP_CANCELED,  // 벙 삭제 → 확정 참여자
    MEETUP_APPLIED,   // 참여 신청 → 주최자
    MEETUP_APPROVED,  // 참여 승인 → 신청자(+주최자)
    MEETUP_REJECTED,  // 참여 거절 → 신청자(+주최자)
    OFFICIAL_CREATED, // 공식 일정 등록 → 전체
    OFFICIAL_UPDATED, // 공식 일정 수정 → 그날 참여자
    BROADCAST         // 관리자 전체 알림
}
