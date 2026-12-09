package com.ssb.scheduler.service;

import java.util.List;
import java.util.Set;

/**
 * 이메일 도메인 오타 찾기 (예: naver.ocm → naver.com, gmial.com → gmail.com)
 * - 자주 쓰는 메일 도메인과 '한 글자'만 다르면 오타로 봄 (빠짐·추가·바뀜·앞뒤 자리 바뀜)
 * - 실제로 있는 비슷한 도메인(mail.com, ymail.com 등)은 오타로 보지 않음
 * - 프론트 utils/emailTypo.js 와 같은 규칙
 */
public final class EmailTypo {

    static final List<String> COMMON = List.of(
            "naver.com", "gmail.com", "daum.net", "hanmail.net", "nate.com", "kakao.com",
            "icloud.com", "hotmail.com", "outlook.com", "yahoo.com");

    /** 진짜로 있는 도메인: 오타 아님 */
    static final Set<String> REAL = Set.of(
            "mail.com", "email.com", "ymail.com", "live.com", "msn.com", "me.com", "gmx.com", "naver.co.kr");

    private EmailTypo() {
    }

    /** 모임 규칙: 이메일은 .com 또는 .net 으로 끝나야 함 (a.a 같은 가짜·오타 주소 막기) */
    public static boolean hasAllowedEnding(String email) {
        String e = email == null ? "" : email.trim().toLowerCase();
        int at = e.lastIndexOf('@');
        String domain = at < 0 ? "" : e.substring(at + 1);
        return (domain.endsWith(".com") || domain.endsWith(".net")) && domain.length() > 4 && !domain.startsWith(".");
    }

    /** 오타로 보이면 고친 이메일, 아니면 null */
    public static String suggest(String email) {
        if (email == null) {
            return null;
        }
        String e = email.trim().toLowerCase();
        int at = e.lastIndexOf('@');
        if (at <= 0 || at == e.length() - 1) {
            return null;
        }
        String domain = e.substring(at + 1);
        if (COMMON.contains(domain) || REAL.contains(domain)) {
            return null;
        }
        for (String c : COMMON) {
            if (distance(domain, c) == 1) {
                return e.substring(0, at + 1) + c;
            }
        }
        return null;
    }

    /** 두 문자열을 같게 만드는 최소 편집 수 (앞뒤 자리 바꿈도 1번으로 셈) */
    static int distance(String a, String b) {
        if (Math.abs(a.length() - b.length()) > 1) {
            return 2;
        }
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            d[i][0] = i;
        }
        for (int j = 0; j <= b.length(); j++) {
            d[0][j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
                }
            }
        }
        return d[a.length()][b.length()];
    }
}
