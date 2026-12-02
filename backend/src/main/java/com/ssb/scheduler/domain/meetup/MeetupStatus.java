package com.ssb.scheduler.domain.meetup;

public enum MeetupStatus {
    OPEN,     // 모집 중 (정원이 차거나 날짜가 지나면 화면에서는 '마감'으로 계산)
    CLOSED,   // 주최자가 수동 마감
    CANCELED  // 취소
}
