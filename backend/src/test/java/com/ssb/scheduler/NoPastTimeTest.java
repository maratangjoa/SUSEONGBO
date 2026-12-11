package com.ssb.scheduler;

import static org.assertj.core.api.Assumptions.assumeThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.meetup.Meetup;
import com.ssb.scheduler.domain.meetup.MeetupCategory;
import com.ssb.scheduler.domain.meetup.MeetupRepository;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.official.OfficialParticipation;
import com.ssb.scheduler.domain.official.OfficialParticipationRepository;
import com.ssb.scheduler.domain.official.OfficialSchedule;
import com.ssb.scheduler.domain.official.OfficialScheduleRepository;
import com.ssb.scheduler.security.RateLimiter;

import tools.jackson.databind.ObjectMapper;

/** 지난 시간에는 벙 만들기·참여, 공식일정 참여 등록을 할 수 없음 */
@SpringBootTest(properties = {
        "app.jwt.secret=test-secret-key-for-ci-only-0123456789-abcdefghij",
        "app.mail.enabled=false",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=file:../db/schema.sql",
})
@AutoConfigureMockMvc
class NoPastTimeTest {

    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MemberRepository memberRepository;
    @Autowired MeetupRepository meetupRepository;
    @Autowired OfficialScheduleRepository scheduleRepository;
    @Autowired OfficialParticipationRepository participationRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired RateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter.clearAll();
        // 자정 가까이(00~02시, 22시 이후)에는 '오늘 1시간 전/뒤'가 날짜를 넘어가므로 건너뜀
        int hour = Times.now().getHour();
        assumeThat(hour >= 2 && hour <= 21).isTrue();
    }

    @Test
    @DisplayName("벙: 지난 시간으로 만들기·바꾸기 불가, 시작한 벙은 참여 불가")
    void meetupRules() throws Exception {
        Member host = member();
        String t = token(host);
        LocalDateTime now = Times.now();

        // 1시간 전 시작 → 거절, 1시간 뒤 → 성공
        createMeetup(t, now.minusHours(1)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(Matchers.containsString("지난 시간")));
        String body = createMeetup(t, now.plusHours(1)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(body).get("id").asLong();

        // 시간을 지난 시간으로 바꾸기 → 거절
        mvc.perform(put("/api/meetups/" + id).header("Authorization", t).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(meetupBody(now.minusHours(1))))).andExpect(status().isBadRequest());

        // 이미 시작한 벙(앱과 같은 방식으로 저장): 다른 회원 참여 불가, 목록에서 모집 마감
        LocalDateTime started = now.minusMinutes(30);
        Meetup m = meetupRepository.save(new Meetup(MeetupCategory.ETC, "시작한 벙", null, started.toLocalDate(),
                started.toLocalTime(), started.toLocalTime().plusHours(1), null, (short) 6, null, host));
        mvc.perform(post("/api/meetups/" + m.getId() + "/join").header("Authorization", token(member())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(Matchers.containsString("이미 시작한 벙")));
    }

    @Test
    @DisplayName("공식일정: 오늘 지난 시작 시간 불가, 이미 참여 중이면 시작 시간 그대로 두고 끝 시간만 바꾸기 가능")
    void officialRules() throws Exception {
        LocalDateTime now = Times.now();
        String day = now.toLocalDate().toString();
        Member a = member();
        String ta = token(a);

        // 새로 참여: 시작이 지난 시간 → 거절
        join(ta, day, now.minusHours(1), now.plusHours(2)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(Matchers.containsString("이미 지난 시간")));
        // 끝나는 시간까지 지남 → 거절
        join(ta, day, now.minusHours(2).toLocalTime(), now.minusMinutes(10).toLocalTime()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(Matchers.containsString("이미 끝난 시간")));
        // 지금 이후 → 성공
        join(ta, day, now.plusMinutes(10), now.plusHours(2)).andExpect(status().isOk());

        // 이미 참여 중(1시간 전부터 와 있음) → 시작 그대로, 끝만 늘리기는 가능 / 시작을 다른 지난 시간으로 바꾸기는 불가
        Member b = member();
        String tb = token(b);
        OfficialSchedule s = scheduleRepository.findByScheduleDate(now.toLocalDate()).orElseThrow();
        LocalTime bStart = now.minusHours(1).toLocalTime();
        participationRepository.save(OfficialParticipation.self(s, b, bStart, now.plusHours(1).toLocalTime()));
        join(tb, day, bStart, now.plusHours(2).toLocalTime()).andExpect(status().isOk());
        join(tb, day, bStart.minusMinutes(30), now.plusHours(2).toLocalTime()).andExpect(status().isBadRequest());
    }

    private ResultActions createMeetup(String t, LocalDateTime start) throws Exception {
        return mvc.perform(post("/api/meetups").header("Authorization", t).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(meetupBody(start))));
    }

    private Map<String, Object> meetupBody(LocalDateTime start) {
        return Map.of("category", "STRATEGY", "title", "테스트 벙", "date", start.toLocalDate().toString(),
                "startTime", start.format(HM), "endTime", start.plusHours(1).format(HM), "capacity", 4);
    }

    private ResultActions join(String t, String day, LocalDateTime start, LocalDateTime end) throws Exception {
        return join(t, day, start.toLocalTime(), end.toLocalTime());
    }

    private ResultActions join(String t, String day, LocalTime start, LocalTime end) throws Exception {
        return mvc.perform(put("/api/official/" + day + "/participation").header("Authorization", t)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("startTime", start.format(HM), "endTime", end.format(HM),
                        "guests", List.of()))));
    }

    private Member member() {
        String id = "t" + UUID.randomUUID().toString().replace("-", "").substring(0, 7);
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
