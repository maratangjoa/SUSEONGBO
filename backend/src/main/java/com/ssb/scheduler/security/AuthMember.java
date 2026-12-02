package com.ssb.scheduler.security;

import com.ssb.scheduler.domain.member.Role;

/** 로그인한 회원 정보 (컨트롤러에서 @AuthenticationPrincipal 로 받음) */
public record AuthMember(Long id, String name, Role role) {

    public boolean isManager() {
        return role == Role.OWNER || role == Role.MANAGER;
    }

    public boolean isOwner() {
        return role == Role.OWNER;
    }
}
