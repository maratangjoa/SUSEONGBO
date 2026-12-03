package com.ssb.scheduler.domain.notification;

public enum NotificationType {
    MEETUP_CREATED,   // 새 개별 일정(벙) 등록 → 전체
    MEETUP_UPDATED,   // 벙 수정 → 확정 참여자
    MEETUP_CANCELED,  // 벙 삭제 → 확정 참여자
    MEETUP_APPLIED,   // 참여 신청 → 주최자
    MEETUP_APPROVED,  // 참여 승인 → 신청자(+주최자)
    MEETUP_REJECTED,  // 참여 거절 → 신청자(+주최자)
    OFFICIAL_JOINED,   // 공식일정 참여 등록 → 전체
    OFFICIAL_UPDATED,  // 공식일정 참여 시간·방 번호 수정 → 같은 날짜 참여자
    OFFICIAL_CANCELED, // 공식일정 참여 취소 → 같은 날짜 참여자
    BROADCAST         // 관리자 전체 알림
}
