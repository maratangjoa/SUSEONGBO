package com.ssb.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.ssb.scheduler.domain.former.FormerMemberRepository;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.member.Role;
import com.ssb.scheduler.security.RateLimiter;

import tools.jackson.databind.ObjectMapper;

/**
 * 가입 거절·추방·탈퇴 → 회원 테이블에서 삭제 + 이전 회원 테이블 기록 → 재가입 차단 규칙 확인.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=test-secret-key-for-ci-only-0123456789-abcdefghij",
        "app.mail.enabled=false",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=file:../db/schema.sql",
})
@AutoConfigureMockMvc
class MemberLifecycleTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MemberRepository memberRepository;
    @Autowired FormerMemberRepository formerRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired RateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter.clearAll();
    }

    @Test
    @DisplayName("가입 → 이메일로 로그인(승인 대기면 차단) → 승인 후 로그인")
    void signupAndEmailLogin() throws Exception {
        String email = unique() + "@SuSeongBo-Test.com";
        signup(email, "password12").andExpect(status().isCreated());
        login(email.toLowerCase(), "password12").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PENDING"));

        Member m = memberRepository.findByEmailIgnoreCase(email).orElseThrow();
        String owner = ownerToken();
        mvc.perform(patch("/api/members/" + m.getId() + "/approve").header("Authorization", owner))
                .andExpect(status().isOk());
        login(email, "password12").andExpect(status().isOk()).andExpect(jsonPath("$.member.email").value(email.toLowerCase()));

        // 대소문자만 다른 같은 이메일로는 다시 가입 불가
        signup(email.toUpperCase(), "password12").andExpect(status().isConflict());
    }

    @Test
    @DisplayName("이메일 규칙: .com/.net 이 아니면 거절, 자주 쓰는 도메인 오타는 고친 주소 안내")
    void emailRules() throws Exception {
        signup(unique() + "@a.a", "password12").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EMAIL_INVALID"));
        signup(unique() + "@school.ac.kr", "password12").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EMAIL_INVALID"));
        signup("x" + unique() + "@naver.ocm", "password12").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EMAIL_TYPO"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("@naver.com")));
    }

    @Test
    @DisplayName("가입 거절 → 회원 테이블에서 삭제, 이전 회원(REJECTED) 기록, 같은 이메일 재가입 불가")
    void rejectDeletesAndBlocks() throws Exception {
        String email = unique() + "@suseongbo-test.com";
        signup(email, "password12").andExpect(status().isCreated());
        Long id = memberRepository.findByEmailIgnoreCase(email).orElseThrow().getId();

        mvc.perform(patch("/api/members/" + id + "/reject").header("Authorization", ownerToken()))
                .andExpect(status().isOk());

        assertThat(memberRepository.findById(id)).isEmpty();
        assertThat(formerRepository.findById(id)).get().satisfies(f -> {
            assertThat(f.getStatus().name()).isEqualTo("REJECTED");
            assertThat(f.getEmail()).isEqualTo(email);
            assertThat(f.getRemovedBy()).isNotNull();
        });
        signup(email, "password12").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_BLOCKED"));
        mvc.perform(get("/api/auth/check-email").param("email", email))
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.reason").value(org.hamcrest.Matchers.containsString("관리자")));
    }

    @Test
    @DisplayName("추방 → 삭제·기록, 로그인 불가, 재가입 불가 / 지난 벙 기록은 '(탈퇴 회원)'으로 남음")
    void banDeletesAndKeepsPastMeetup() throws Exception {
        Member m = activeMember("password12");
        Long meetupId = jdbc.queryForObject("insert into meetups (category, title, meetup_date, start_time, end_time, "
                + "capacity, host_id, status) values ('STRATEGY', '지난 벙', current_date - 7, '14:00', '18:00', 4, ?, 'CLOSED') "
                + "returning id", Long.class, m.getId());
        String access = token(m.getEmail(), "password12");

        mvc.perform(patch("/api/members/" + m.getId() + "/ban").header("Authorization", ownerToken()))
                .andExpect(status().isOk());

        assertThat(memberRepository.findById(m.getId())).isEmpty();
        assertThat(formerRepository.findById(m.getId()).orElseThrow().getStatus().name()).isEqualTo("BANNED");
        // 이미 받은 접근 토큰도 바로 막힘
        mvc.perform(get("/api/me").header("Authorization", access)).andExpect(status().isUnauthorized());
        login(m.getEmail(), "password12").andExpect(status().isUnauthorized());
        signup(m.getEmail(), "password12").andExpect(status().isForbidden());
        // 지난 벙은 남고 주최자 칸만 비어 있음
        assertThat(jdbc.queryForObject("select host_id from meetups where id = ?", Long.class, meetupId)).isNull();
        mvc.perform(get("/api/meetups/" + meetupId).header("Authorization", ownerToken()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.host.name").value("(탈퇴 회원)"));
    }

    @Test
    @DisplayName("탈퇴 → 30일 동안 같은 이메일 재가입 불가, 관리자가 기록을 지우면 가입 가능")
    void withdrawWaitsThirtyDays() throws Exception {
        Member m = activeMember("password12");
        String access = token(m.getEmail(), "password12");

        mvc.perform(delete("/api/me").header("Authorization", access).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("password", "password12")))).andExpect(status().isOk());

        assertThat(memberRepository.findById(m.getId())).isEmpty();
        assertThat(formerRepository.findById(m.getId()).orElseThrow().getRemovedBy()).isNull();
        signup(m.getEmail(), "password12").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("REJOIN_WAIT"));

        // 31일 지난 것으로 바꾸면 가입 가능
        jdbc.update("update former_members set removed_at = now() - interval '31 days' where id = ?", m.getId());
        String email2 = m.getEmail();
        mvc.perform(get("/api/auth/check-email").param("email", email2)).andExpect(jsonPath("$.available").value(true));

        // 다시 30일 안으로 돌리고, 관리자가 기록 삭제(재가입 허용)
        jdbc.update("update former_members set removed_at = now() where id = ?", m.getId());
        mvc.perform(get("/api/admin/former-members").header("Authorization", ownerToken()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[?(@.id == " + m.getId() + ")].rejoinFrom").isNotEmpty());
        mvc.perform(delete("/api/admin/former-members/" + m.getId()).header("Authorization", ownerToken()))
                .andExpect(status().isOk());
        signup(email2, "password12").andExpect(status().isCreated());
    }

    @Test
    @DisplayName("방 번호: 20~33번 하나만")
    void roomRule() throws Exception {
        String owner = ownerToken();
        Map<String, Object> body = new HashMap<>(Map.of("category", "STRATEGY", "title", "테스트 벙",
                "date", java.time.LocalDate.now().plusDays(3).toString(), "startTime", "14:00", "endTime", "18:00",
                "capacity", 4));
        for (String bad : List.of("19", "34", "28,29", "큰방")) {
            body.put("room", bad);
            mvc.perform(post("/api/meetups").header("Authorization", owner).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        }
        body.put("room", "28번");
        mvc.perform(post("/api/meetups").header("Authorization", owner).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.room").value("28"));
    }

    @Test
    @DisplayName("입력 글자 수 제한: 너무 긴 값은 400")
    void inputLengthLimits() throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("password", "password12", "name", "가".repeat(21),
                "birthYear", 98, "gender", "M", "email", unique() + "@suseongbo-test.com"));
        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        body.put("name", unique().substring(0, 8));
        body.put("email", "a".repeat(95) + "@x.com");
        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
    }

    // ---------- 도우미 ----------

    private String unique() {
        return "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    private ResultActions signup(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("password", password, "name", unique().substring(0, 8),
                        "birthYear", 98, "gender", "F", "email", email))));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", password, "keepLogin", false))));
    }

    private String token(String email, String password) throws Exception {
        String body = login(email, password).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("accessToken").asString();
    }

    private Member activeMember(String password) {
        String id = unique();
        Member m = new Member(id + "@suseongbo-test.com", passwordEncoder.encode(password), id, (short) 1995, "M", null);
        m.approve();
        return memberRepository.save(m);
    }

    private String ownerToken() throws Exception {
        Member o = activeMember("ownerPass1");
        o.changeRole(Role.OWNER);
        memberRepository.save(o);
        return token(o.getEmail(), "ownerPass1");
    }
}
