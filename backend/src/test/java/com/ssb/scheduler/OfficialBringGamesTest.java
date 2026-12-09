package com.ssb.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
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

import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.member.Role;
import com.ssb.scheduler.security.RateLimiter;

import tools.jackson.databind.ObjectMapper;

/** v1.10: 공식일정 '오늘 가져올 게임' */
@SpringBootTest(properties = {
        "app.jwt.secret=test-secret-key-for-ci-only-0123456789-abcdefghij",
        "app.mail.enabled=false",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=file:../db/schema.sql",
})
@AutoConfigureMockMvc
class OfficialBringGamesTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MemberRepository memberRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired RateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter.clearAll();
    }

    @Test
    @DisplayName("참여자만 적기 · 중복 이름 합치기 · 게임별 모아보기 · 참여 취소하면 같이 지움")
    void bringGamesFlow() throws Exception {
        String day = Times.today().plusDays(40).toString();
        Member a = activeMember();
        Member b = activeMember();
        Member outsider = activeMember();
        String ta = token(a), tb = token(b), to = token(outsider);

        join(ta, day).andExpect(status().isOk());
        join(tb, day).andExpect(status().isOk());

        // 참여 안 한 사람은 못 적음
        saveGames(to, day, List.of("카탄")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/official/" + day + "/games").header("Authorization", to))
                .andExpect(status().isOk()).andExpect(jsonPath("$.canEdit").value(false));

        // 공백·대소문자 중복은 하나로
        saveGames(ta, day, List.of(" 카탄 ", "Splendor", "splendor", "")).andExpect(status().isOk())
                .andExpect(jsonPath("$.mine.length()").value(2)).andExpect(jsonPath("$.canEdit").value(true));
        saveGames(tb, day, List.of("SPLENDOR")).andExpect(status().isOk());

        // 두 명이 가져오는 게임이 먼저
        mvc.perform(get("/api/official/" + day + "/games").header("Authorization", to))
                .andExpect(jsonPath("$.games.length()").value(2))
                .andExpect(jsonPath("$.games[0].name").value("Splendor"))
                .andExpect(jsonPath("$.games[0].bringers.length()").value(2))
                .andExpect(jsonPath("$.games[1].name").value("카탄"));

        // 다시 저장하면 바꿔치기
        saveGames(ta, day, List.of("아줄")).andExpect(jsonPath("$.mine[0]").value("아줄"));

        // 6개는 거절
        saveGames(ta, day, List.of("a", "b", "c", "d", "e", "f")).andExpect(status().isBadRequest());

        // 참여 취소 → 내 게임도 삭제
        mvc.perform(delete("/api/official/" + day + "/participation").header("Authorization", ta))
                .andExpect(status().is2xxSuccessful());
        assertThat(jdbc.queryForObject("select count(*) from official_bring_games where member_id = ?",
                Integer.class, a.getId())).isZero();
        assertThat(jdbc.queryForObject("select count(*) from official_bring_games where member_id = ?",
                Integer.class, b.getId())).isEqualTo(1);
    }

    @Test
    @DisplayName("방장·부방장은 부적절한 게임 이름을 지울 수 있음 (적은 사람 모두에게서), 일반 회원은 403")
    void managerRemovesGame() throws Exception {
        String day = Times.today().plusDays(41).toString();
        Member a = activeMember();
        Member b = activeMember();
        Member manager = activeMember();
        manager.changeRole(Role.MANAGER);
        memberRepository.save(manager);
        String ta = token(a), tb = token(b), tm = token(manager);
        join(ta, day);
        join(tb, day);
        saveGames(ta, day, List.of("나쁜이름", "카탄")).andExpect(status().isOk());
        saveGames(tb, day, List.of("나쁜이름")).andExpect(status().isOk());

        mvc.perform(get("/api/official/" + day + "/games").header("Authorization", ta))
                .andExpect(jsonPath("$.canManage").value(false));
        mvc.perform(delete("/api/official/" + day + "/games").param("name", "나쁜이름").header("Authorization", ta))
                .andExpect(status().isForbidden());

        mvc.perform(delete("/api/official/" + day + "/games").param("name", " 나쁜이름 ").header("Authorization", tm))
                .andExpect(status().isOk()).andExpect(jsonPath("$.canManage").value(true))
                .andExpect(jsonPath("$.games.length()").value(1))
                .andExpect(jsonPath("$.games[0].name").value("카탄"));
        mvc.perform(delete("/api/official/" + day + "/games").param("name", "나쁜이름").header("Authorization", tm))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("지난 날짜는 적을 수 없음")
    void pastDateRejected() throws Exception {
        LocalDate past = Times.today().minusDays(1);
        Member a = activeMember();
        saveGames(token(a), past.toString(), List.of("카탄")).andExpect(status().isBadRequest());
    }

    private ResultActions join(String t, String day) throws Exception {
        return mvc.perform(put("/api/official/" + day + "/participation").header("Authorization", t)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("startTime", "19:00", "endTime", "22:00", "guests", List.of()))));
    }

    private ResultActions saveGames(String t, String day, List<String> games) throws Exception {
        return mvc.perform(put("/api/official/" + day + "/games").header("Authorization", t)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("games", games))));
    }

    private Member activeMember() {
        String id = "g" + UUID.randomUUID().toString().replace("-", "").substring(0, 7);
        Member m = new Member(id + "@suseongbo-test.com", passwordEncoder.encode("pw123456"), id, (short) 1995, "M", null);
        m.approve();
        return memberRepository.save(m);
    }

    private String token(Member m) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", m.getEmail(), "password", "pw123456",
                                "keepLogin", false))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("accessToken").asString();
    }
}
