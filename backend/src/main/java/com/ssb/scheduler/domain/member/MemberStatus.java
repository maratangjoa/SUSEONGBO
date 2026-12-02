package com.ssb.scheduler.domain.member;

public enum MemberStatus {
    PENDING,  // 승인 대기
    ACTIVE,   // 활동
    REJECTED, // 가입 거절
    BANNED,   // 강퇴
    WITHDRAWN // 탈퇴
}
