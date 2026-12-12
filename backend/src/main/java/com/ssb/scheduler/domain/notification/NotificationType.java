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
    OFFICIAL_JOINED(true),   // 공식일정 참여 등록 → 전체 회원
    OFFICIAL_UPDATED(true),  // 공식일정 참여 시간·방 번호 수정 → 같은 날짜 참여자
    OFFICIAL_CANCELED(true), // 공식일정 참여 취소 → 같은 날짜 참여자
    MEETUP_REMINDER(true),   // 벙 시작 1시간 전 → 확정 참여자
    OFFICIAL_REMINDER(true), // 공식일정 내 시작 시간 1시간 전 → 본인
    BROADCAST(false),        // 관리자 공지 알림 → 전체 (끌 수 없음)
    DORMANCY_WARNING(false),        // 휴면 전환 2주·1주 전 경고 → 본인
    ATTENDANCE_CANCELED(false),     // 노쇼 확정 등으로 출석 취소 → 본인
    NOSHOW_REPORTED(false),         // 노쇼 신고 접수 → 방장·부방장
    DORMANT_RELEASE_REQUEST(false); // 휴면 해제 요청 → 방장·부방장

    private final boolean optional;

    NotificationType(boolean optional) {
        this.optional = optional;
    }

    public boolean isOptional() {
        return optional;
    }
}
