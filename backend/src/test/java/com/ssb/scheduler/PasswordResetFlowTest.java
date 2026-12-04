package com.ssb.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.security.RateLimiter;

import jakarta.mail.internet.MimeMessage;
import jakarta.servlet.http.Cookie;

/**
 * 비밀번호 재설정 전체 흐름을 실제로 실행해 보는 테스트.
 * DB: GitHub Actions 의 PostgreSQL (db/schema.sql 로 테이블 생성)
 * 메일: GreenMail 가짜 SMTP 서버로 실제 발송 → 받은 메일에서 인증코드를 꺼내 입력
 */
@SpringBootTest(properties = {
        "app.jwt.secret=test-secret-key-for-ci-only-0123456789-abcdefghij",
        "app.mail.enabled=true",
        "app.mail.from=no-reply@suseongbo.test",
        "spring.mail.host=localhost",
        "spring.mail.port=3025",
        "spring.mail.username=ssb",
        "spring.mail.password=secret",
        "spring.mail.properties.mail.smtp.starttls.enable=false",
        "spring.mail.properties.mail.smtp.starttls.required=false",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=file:../db/schema.sql",
})
@AutoConfigureMockMvc
class PasswordResetFlowTest {

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP)
            .withConfiguration(GreenMailConfiguration.aConfig().withUser("ssb", "secret"))
            .withPerMethodLifecycle(false);

    private static final Pattern CODE = Pattern.compile("인증코드는 (\\d{6}) 입니다");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MemberRepository memberRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired RateLimiter rateLimiter;

    @BeforeEach
    void setUp() throws Exception {
        rateLimiter.clearAll();
        greenMail.purgeEmailFromAllMailboxes();
    }

    @Test
    @DisplayName("요청 → 메일로 6자리 코드 수신 → 틀린 코드 거절 → 맞는 코드로 변경 → 새 비밀번호로 로그인")
    void fullFlow() throws Exception {
        Member m = newMember("oldPassword1");

        requestReset(m).andExpect(status().isOk());

        // 1) 실제로 메일이 갔는지, 받는 사람·제목·코드 확인
        assertThat(greenMail.waitForIncomingEmail(5000, 1)).isTrue();
        MimeMessage mail = greenMail.getReceivedMessages()[0];
        assertThat(mail.getAllRecipients()[0].toString()).isEqualTo(m.getEmail());
        assertThat(mail.getSubject()).contains("비밀번호 재설정 인증코드");
        String code = codeFrom(mail);
        assertThat(code).matches("\\d{6}");

        // 2) DB 에는 코드 원문이 아니라 해시만 저장
        String saved = jdbc.queryForObject(
                "select code_hash from password_reset_codes where member_id = ? order by id desc limit 1",
                String.class, m.getId());
        assertThat(saved).hasSize(64).isNotEqualTo(code);

        // 3) 틀린 코드 → 400, 비밀번호 그대로
        String wrong = code.equals("000000") ? "111111" : "000000";
        confirm(m, wrong, "newPassword1").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("인증코드가 올바르지 않습니다."));
        login(m.getLoginId(), "oldPassword1", false).andExpect(status().isOk());

        // 4) 맞는 코드 → 변경 성공
        confirm(m, code, "newPassword1").andExpect(status().isOk());

        // 5) 새 비밀번호로 로그인 성공, 옛 비밀번호는 실패
        login(m.getLoginId(), "newPassword1", false).andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
        login(m.getLoginId(), "oldPassword1", false).andExpect(status().isUnauthorized());

        // 6) 같은 코드는 다시 못 씀
        confirm(m, code, "anotherPass1").andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("10분이 지난 코드는 거절")
    void expiredCode() throws Exception {
        Member m = newMember("oldPassword1");
        requestReset(m).andExpect(status().isOk());
        String code = codeFrom(lastMail());

        jdbc.update("update password_reset_codes set expires_at = now() - interval '1 minute' where member_id = ?", m.getId());

        confirm(m, code, "newPassword1").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("인증코드가 만료되었습니다. 다시 요청해 주세요."));
    }

    @Test
    @DisplayName("5번 틀리면 맞는 코드도 거절 (코드 맞히기 방지)")
    void tooManyWrongCodes() throws Exception {
        Member m = newMember("oldPassword1");
        requestReset(m).andExpect(status().isOk());
        String code = codeFrom(lastMail());
        String wrong = code.equals("000000") ? "111111" : "000000";

        for (int i = 0; i < 5; i++) {
            confirm(m, wrong, "newPassword1").andExpect(status().isBadRequest());
        }
        confirm(m, code, "newPassword1").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("인증코드가 만료되었습니다. 다시 요청해 주세요."));
        Integer attempts = jdbc.queryForObject(
                "select attempts from password_reset_codes where member_id = ? order by id desc limit 1",
                Integer.class, m.getId());
        assertThat(attempts).isEqualTo(5);
    }

    @Test
    @DisplayName("1분 안에 다시 요청하면 응답은 같지만 메일은 1통만")
    void resendTooFast() throws Exception {
        Member m = newMember("oldPassword1");
        requestReset(m).andExpect(status().isOk());
        requestReset(m).andExpect(status().isOk());
        assertThat(greenMail.waitForIncomingEmail(3000, 1)).isTrue();
        Thread.sleep(1500);
        assertThat(greenMail.getReceivedMessages()).hasSize(1);
    }

    @Test
    @DisplayName("아이디·이메일이 맞지 않아도 같은 응답(200), 메일은 안 보냄 → 회원 여부 노출 없음")
    void unknownMember() throws Exception {
        Member m = newMember("oldPassword1");
        mvc.perform(post("/api/auth/password-reset/request").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("loginId", m.getLoginId(), "email", "other@suseongbo.test"))))
                .andExpect(status().isOk());
        Thread.sleep(1500);
        assertThat(greenMail.getReceivedMessages()).isEmpty();
    }

    @Test
    @DisplayName("재설정하면 다른 기기의 로그인 유지가 풀림")
    void resetLogsOutOtherDevices() throws Exception {
        Member m = newMember("oldPassword1");
        Cookie rt = tokenCookie(login(m.getLoginId(), "oldPassword1", true).andExpect(status().isOk())
                .andReturn().getResponse(), "ssb_rt");
        rt = tokenCookie(refresh(rt).andExpect(status().isOk()).andReturn().getResponse(), "ssb_rt"); // 쿠키 동작 확인 + 갱신된 쿠키

        requestReset(m).andExpect(status().isOk());
        confirm(m, codeFrom(lastMail()), "newPassword1").andExpect(status().isOk());

        refresh(rt).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("로그인 유지 토큰은 HttpOnly 쿠키로만 전달, 본문에는 없음 + 쿠키로 갱신")
    void refreshTokenInHttpOnlyCookie() throws Exception {
        Member m = newMember("oldPassword1");
        var res = login(m.getLoginId(), "oldPassword1", true).andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn().getResponse();
        String setCookie = res.getHeaders("Set-Cookie").stream().filter(h -> h.startsWith("ssb_rt=") && h.length() > 10)
                .findFirst().orElseThrow();
        assertThat(setCookie).contains("HttpOnly").contains("Secure").contains("SameSite=Strict").contains("Max-Age");
        Cookie rt = tokenCookie(res, "ssb_rt");

        // 다른 사이트에서 보낸 것처럼 X-Requested-With 없으면 거절
        mvc.perform(post("/api/auth/refresh").cookie(rt)).andExpect(status().isForbidden());
        // 정상 갱신 → 새 접근 토큰 + 새 쿠키, 옛 쿠키는 다시 못 씀
        var again = refresh(rt).andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn().getResponse();
        assertThat(tokenCookie(again, "ssb_rt").getValue()).isNotEqualTo(rt.getValue());
        refresh(rt).andExpect(status().isUnauthorized());

        // 로그인 유지 안 하면 브라우저 닫으면 사라지는 쿠키 (Max-Age 없음)
        String session = login(m.getLoginId(), "oldPassword1", false).andReturn().getResponse()
                .getHeaders("Set-Cookie").stream().filter(h -> h.startsWith("ssb_rts=") && h.length() > 10)
                .findFirst().orElseThrow();
        assertThat(session).doesNotContain("Max-Age");
    }

    @Test
    @DisplayName("아이디 찾기: 화면에 안 보여주고 이메일로 발송, 없는 회원도 같은 응답")
    void findIdByEmail() throws Exception {
        Member m = newMember("oldPassword1");
        mvc.perform(post("/api/auth/find-id").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("name", m.getName(), "email", m.getEmail()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.maskedLoginId").doesNotExist());
        assertThat(lastMail().getContent().toString()).contains(m.getLoginId());

        greenMail.purgeEmailFromAllMailboxes();
        mvc.perform(post("/api/auth/find-id").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("name", "없는사람", "email", "nobody@suseongbo.test"))))
                .andExpect(status().isOk());
        Thread.sleep(1500);
        assertThat(greenMail.getReceivedMessages()).isEmpty();
    }

    @Test
    @DisplayName("푸시 주소는 실제 푸시 서버만 허용 (내부망 공격 SSRF 차단)")
    void pushEndpointWhitelist() throws Exception {
        Member m = newMember("oldPassword1");
        String access = json.readTree(login(m.getLoginId(), "oldPassword1", false).andReturn().getResponse()
                .getContentAsString()).get("accessToken").asText();
        for (String bad : new String[] {"http://169.254.169.254/latest/meta-data", "https://localhost/x",
                "https://fcm.googleapis.com.evil.com/x", "http://fcm.googleapis.com/x"}) {
            subscribe(access, bad).andExpect(status().isBadRequest());
        }
        subscribe(access, "https://fcm.googleapis.com/fcm/send/abc123").andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("보안 헤더(CSP·클릭재킹 방지 등)가 붙음")
    void securityHeaders() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/auth/check-id")
                        .param("loginId", "someone"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Content-Security-Policy", org.hamcrest.Matchers.containsString("frame-ancestors 'none'")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("X-Frame-Options", "DENY"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    @DisplayName("너무 긴 비밀번호(72바이트 초과)는 400")
    void tooLongPassword() throws Exception {
        Member m = newMember("oldPassword1");
        requestReset(m).andExpect(status().isOk());
        String longKorean = "가".repeat(30); // 90바이트
        confirm(m, codeFrom(lastMail()), longKorean).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("로그인 10번 틀리면 15분 제한 (맞는 비밀번호도 429)")
    void loginLockout() throws Exception {
        Member m = newMember("oldPassword1");
        for (int i = 0; i < 10; i++) {
            login(m.getLoginId(), "wrongPass" + i, false).andExpect(status().isUnauthorized());
        }
        login(m.getLoginId(), "oldPassword1", false).andExpect(status().isTooManyRequests());
    }

    // ---------- 도우미 ----------

    private Member newMember(String rawPassword) {
        String id = "t" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Member m = new Member(id, passwordEncoder.encode(rawPassword), id, (short) 1998, "M",
                id + "@suseongbo.test", null);
        m.approve();
        return memberRepository.save(m);
    }

    private ResultActions requestReset(Member m) throws Exception {
        return mvc.perform(post("/api/auth/password-reset/request").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("loginId", m.getLoginId(), "email", m.getEmail()))));
    }

    private ResultActions confirm(Member m, String code, String newPassword) throws Exception {
        return mvc.perform(post("/api/auth/password-reset/confirm").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("loginId", m.getLoginId(), "code", code, "newPassword", newPassword))));
    }

    private ResultActions login(String loginId, String password, boolean keep) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("loginId", loginId, "password", password, "keepLogin", keep))));
    }

    /** 응답에서 값이 있는 로그인 쿠키 꺼내기 */
    private Cookie tokenCookie(org.springframework.mock.web.MockHttpServletResponse res, String name) {
        return java.util.Arrays.stream(res.getCookies())
                .filter(c -> c.getName().equals(name) && !c.getValue().isBlank())
                .reduce((a, b) -> b).orElseThrow(() -> new AssertionError("쿠키 없음: " + name));
    }

    private ResultActions refresh(Cookie rt) throws Exception {
        return mvc.perform(post("/api/auth/refresh").cookie(rt).header("X-Requested-With", "XMLHttpRequest"));
    }

    private ResultActions subscribe(String access, String endpoint) throws Exception {
        return mvc.perform(post("/api/push/subscribe").header("Authorization", "Bearer " + access)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("endpoint", endpoint,
                        "keys", Map.of("p256dh", "BPtestkey", "auth", "authsecret")))));
    }

    private MimeMessage lastMail() {
        assertThat(greenMail.waitForIncomingEmail(5000, 1)).isTrue();
        MimeMessage[] all = greenMail.getReceivedMessages();
        return all[all.length - 1];
    }

    private String codeFrom(MimeMessage mail) throws Exception {
        String text = mail.getContent().toString(); // 한글 본문 디코딩된 값
        Matcher matcher = CODE.matcher(text);
        assertThat(matcher.find()).as("메일 본문에 인증코드: %s", text).isTrue();
        return matcher.group(1);
    }
}
