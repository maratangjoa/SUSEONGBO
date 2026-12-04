package com.ssb.scheduler.domain.former;

/** 이전 회원이 된 이유 */
public enum FormerStatus {
    WITHDRAWN("탈퇴"),   // 본인 탈퇴: 30일 동안 같은 이메일로 재가입 불가
    BANNED("추방"),      // 방장이 강퇴: 재가입 불가
    REJECTED("가입 거절"); // 가입 승인 거절: 재가입 불가

    private final String label;

    FormerStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** 영구 차단(관리자가 기록을 지워야만 다시 가입 가능) */
    public boolean isPermanent() {
        return this != WITHDRAWN;
    }
}
