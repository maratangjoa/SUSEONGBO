package com.ssb.scheduler.domain.member;

/**
 * 회원 테이블에는 승인 대기·활동 회원만 있다.
 * 탈퇴·추방·가입 거절은 회원 테이블에서 지우고 이전 회원(former_members)에 기록한다.
 */
public enum MemberStatus {
    PENDING, // 승인 대기
    ACTIVE   // 활동
}
