package com.ssb.scheduler.web;

import java.time.Duration;
import java.time.OffsetDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.ssb.scheduler.common.ApiException;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 갱신 토큰(로그인 유지용)을 HttpOnly 쿠키로 주고받는다.
 * - HttpOnly: 자바스크립트가 읽을 수 없음 → 해킹 스크립트(XSS)가 토큰을 훔쳐 가지 못함
 * - Secure: HTTPS 에서만 전송
 * - SameSite=Strict: 다른 사이트에서 보낸 요청에는 쿠키가 안 붙음 → CSRF 방지
 * '로그인 유지' = 만료일 있는 쿠키(ssb_rt), 아니면 브라우저 닫으면 사라지는 쿠키(ssb_rts)
 */
@Component
public class AuthCookies {

    static final String KEEP = "ssb_rt";
    static final String SESSION = "ssb_rts";
    /** 쿠키로 인증하는 요청은 이 헤더가 있어야 함 (CSRF 이중 방어) */
    static final String CSRF_HEADER = "X-Requested-With";

    private final boolean secure;

    public AuthCookies(@Value("${app.cookie.secure:true}") boolean secure) {
        this.secure = secure;
    }

    public void write(HttpServletResponse res, String token, OffsetDateTime expiresAt, boolean keep) {
        expire(res, keep ? SESSION : KEEP); // 다른 종류 쿠키만 지움
        ResponseCookie.ResponseCookieBuilder b = ResponseCookie.from(keep ? KEEP : SESSION, token)
                .httpOnly(true).secure(secure).sameSite("Strict").path("/api");
        if (keep) {
            b.maxAge(Duration.between(OffsetDateTime.now(), expiresAt));
        }
        res.addHeader(HttpHeaders.SET_COOKIE, b.build().toString());
    }

    public void clear(HttpServletResponse res) {
        expire(res, KEEP);
        expire(res, SESSION);
    }

    private void expire(HttpServletResponse res, String name) {
        res.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(name, "")
                .httpOnly(true).secure(secure).sameSite("Strict").path("/api").maxAge(0).build().toString());
    }

    /** [토큰, 유지형 여부] 또는 null */
    public Found read(HttpServletRequest req) {
        if (req.getCookies() == null) {
            return null;
        }
        for (Cookie c : req.getCookies()) {
            if ((KEEP.equals(c.getName()) || SESSION.equals(c.getName())) && !c.getValue().isBlank()) {
                return new Found(c.getValue(), KEEP.equals(c.getName()));
            }
        }
        return null;
    }

    public void requireCsrfHeader(HttpServletRequest req) {
        if (!"XMLHttpRequest".equals(req.getHeader(CSRF_HEADER))) {
            throw ApiException.forbidden("허용되지 않은 요청입니다.");
        }
    }

    public record Found(String token, boolean keep) {
    }
}
