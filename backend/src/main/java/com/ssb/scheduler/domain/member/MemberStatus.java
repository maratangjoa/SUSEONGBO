package com.ssb.scheduler.domain.member;

/**
 * 회원 테이블에는 승인 대기·활동·휴면 회원만 있다.
 * 탈퇴·추방·가입 거절은 회원 테이블에서 지우고 이전 회원(former_members)에 기록한다.
 */
public enum MemberStatus {
    PENDING, // 승인 대기
    ACTIVE,  // 활동
    DORMANT  // 휴면: 출석 기한(30일)을 넘겨 모든 기능이 막힘. 본인 해제 요청 → 방장·부방장 승인으로 복구
}
