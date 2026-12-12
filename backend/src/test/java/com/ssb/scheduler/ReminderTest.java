package com.ssb.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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
import org.springframework.transaction.support.TransactionTemplate;

import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.meetup.Meetup;
import com.ssb.scheduler.domain.meetup.MeetupCategory;
import com.ssb.scheduler.domain.meetup.MeetupParticipant;
import com.ssb.scheduler.domain.meetup.MeetupRepository;
import com.ssb.scheduler.domain.meetup.ParticipantStatus;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.official.OfficialParticipation;
import com.ssb.scheduler.domain.official.OfficialParticipationRepository;
import com.ssb.scheduler.domain.official.OfficialSchedule;
import com.ssb.scheduler.domain.official.OfficialScheduleRepository;
import com.ssb.scheduler.security.RateLimiter;
import com.ssb.scheduler.service.ReminderJob;

import tools.jackson.databind.ObjectMapper;

/** 시작 1시간 전 알림 + 공식일정 참여는 전체 회원에게 알림 */
@SpringBootTest(properties = {
        "app.jwt.secret=test-secret-key-for-ci-only-0123456789-abcdefghij",
        "app.mail.enabled=false",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=file:../db/schema.sql",
        "app.reminder.auto=false", // 테스트에서는 run(now) 를 직접 부름
})
@AutoConfigureMockMvc
class ReminderTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ReminderJob reminderJob;
    @Autowired MemberRepository memberRepository;
    @Autowired MeetupRepository meetupRepository;
    @Autowired OfficialScheduleRepository scheduleRepository;
    @Autowired OfficialParticipationRepository participationRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired RateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter.clearAll();
    }

    @Test
    @DisplayName("벙 1시간 전: 확정 참여자에게 한 번만, 시간을 바꾸면 다시 / 1시간 안쪽에 만든 벙은 안 보냄")
    void meetupReminder() {
        // 기준 시각을 넘겨서 테스트 (실행 시각과 무관). 앞으로 30일 뒤 정오 기준
        LocalDateTime now = Times.now().plusDays(30).withHour(12).withMinute(0);
        Member host = member();
        Member guestHost = member();
        Member pending = member();

        long id = tx.execute(s -> {
            Meetup m = new Meetup(MeetupCategory.ETC, "알림 테스트", null, now.toLocalDate(),
                    now.plusMinutes(50).toLocalTime(), now.plusMinutes(170).toLocalTime(), "28", (short) 6, null, host);
            m.addParticipant(MeetupParticipant.self(m, host, ParticipantStatus.CONFIRMED));
            m.addParticipant(MeetupParticipant.self(m, guestHost, ParticipantStatus.CONFIRMED));
            m.addParticipant(MeetupParticipant.self(m, pending, ParticipantStatus.PENDING));
            return meetupRepository.save(m).getId();
        });
        jdbc.update("update meetups set created_at = now() - interval '1 day' where id = ?", id);
        // 아직 1시간 넘게 남은 시각에는 안 보냄
        reminderJob.run(now.minusMinutes(20));
        assertThat(count(host, "MEETUP_REMINDER")).isZero();

        reminderJob.run(now);
        assertThat(count(host, "MEETUP_REMINDER")).isEqualTo(1);
        assertThat(count(guestHost, "MEETUP_REMINDER")).isEqualTo(1);
        assertThat(count(pending, "MEETUP_REMINDER")).isZero(); // 확정 안 된 신청자는 제외

        reminderJob.run(now.plusMinutes(1)); // 다시 돌아도 중복 없음
        assertThat(count(host, "MEETUP_REMINDER")).isEqualTo(1);

        // 시작 시간을 바꾸면 새 시간 기준으로 다시
        tx.executeWithoutResult(s -> {
            Meetup m = meetupRepository.findById(id).orElseThrow();
            m.update(m.getCategory(), m.getTitle(), null, m.getMeetupDate(), now.plusHours(3).toLocalTime(),
                    now.plusHours(5).toLocalTime(), m.getRoom(), m.getCapacity(), null);
        });
        reminderJob.run(now.plusHours(2).plusMinutes(10));
        assertThat(count(host, "MEETUP_REMINDER")).isEqualTo(2);

        // 시작 40분 전에 만든 벙 → 알림 안 보냄 (방금 만들었으니)
        Member host2 = member();
        long fresh = tx.execute(s -> {
            Meetup m = new Meetup(MeetupCategory.ETC, "급벙", null, now.toLocalDate(),
                    now.plusMinutes(40).toLocalTime(), now.plusMinutes(100).toLocalTime(), null, (short) 4, null, host2);
            m.addParticipant(MeetupParticipant.self(m, host2, ParticipantStatus.CONFIRMED));
            return meetupRepository.save(m).getId();
        });
        jdbc.update("update meetups set created_at = ? where id = ?",
                now.atZone(Times.SEOUL).toOffsetDateTime(), fresh);
        reminderJob.run(now);
        assertThat(count(host2, "MEETUP_REMINDER")).isZero();
    }

    @Test
    @DisplayName("공식일정 1시간 전: 본인에게 (게스트 제외)")
    void officialReminder() {
        LocalDateTime now = Times.now().plusDays(31).withHour(15).withMinute(0);
        Member a = member();
        Long pid = tx.execute(s -> {
            OfficialSchedule sc = scheduleRepository.findByScheduleDate(now.toLocalDate())
                    .orElseGet(() -> scheduleRepository.save(new OfficialSchedule(now.toLocalDate())));
            return participationRepository.save(OfficialParticipation.self(sc, a, now.plusMinutes(45).toLocalTime(),
                    now.plusHours(4).toLocalTime())).getId();
        });
        jdbc.update("update official_participations set created_at = now() - interval '1 day' where id = ?", pid);
        reminderJob.run(now);
        assertThat(count(a, "OFFICIAL_REMINDER")).isEqualTo(1);
        reminderJob.run(now.plusMinutes(5));
        assertThat(count(a, "OFFICIAL_REMINDER")).isEqualTo(1);
    }

    @Test
    @DisplayName("공식일정 참여 등록 → 그날 참여하지 않은 회원에게도 알림")
    void officialJoinNotifiesAll() throws Exception {
        Member joiner = member();
        Member other = member(); // 그날 참여 안 함
        String day = Times.today().plusDays(32).toString();
        mvc.perform(put("/api/official/" + day + "/participation").header("Authorization", token(joiner))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("startTime", "18:00", "endTime", "22:00", "guests", List.of()))))
                .andExpect(status().isOk());
        assertThat(count(other, "OFFICIAL_JOINED")).isEqualTo(1);
        assertThat(count(joiner, "OFFICIAL_JOINED")).isZero(); // 본인 제외
    }

    private int count(Member m, String type) {
        return jdbc.queryForObject("select count(*) from notifications where member_id = ? and type = ?",
                Integer.class, m.getId(), type);
    }

    private Member member() {
        String id = "r" + UUID.randomUUID().toString().replace("-", "").substring(0, 7);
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
