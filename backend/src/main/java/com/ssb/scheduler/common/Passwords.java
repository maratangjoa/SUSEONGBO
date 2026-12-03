package com.ssb.scheduler.common;

import java.nio.charset.StandardCharsets;

/** 비밀번호 규칙 */
public final class Passwords {

    /** BCrypt 는 72바이트까지만 읽는다 (한글 1자 = 3바이트). 넘으면 Spring Security 가 오류를 낸다 */
    public static final int MAX_BYTES = 72;

    private Passwords() {
    }

    public static void checkLength(String raw) {
        if (raw == null || raw.length() < 8) {
            throw ApiException.badRequest("비밀번호는 8자 이상입니다.");
        }
        if (raw.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw ApiException.badRequest("비밀번호가 너무 깁니다. (영문 기준 72자, 한글 기준 24자 이하)");
        }
    }
}
