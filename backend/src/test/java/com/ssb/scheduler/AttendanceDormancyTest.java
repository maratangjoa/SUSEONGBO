package com.ssb.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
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
import com.ssb.scheduler.service.AttendanceService;
import com.ssb.scheduler.service.DormancyService;

import tools.jackson.databind.ObjectMapper;

/** v1.8: 자동 출석·게임 메모 자동 추가·노쇼 신고·휴면(경고·전환·해제)·보유 게임 */
@SpringBootTest(properties = {
        "app.jwt.secret=test-secret-key-for-ci-only-0123456789-abcdefghij",
        "app.mail.enabled=false",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=file:../db/schema.sql",
})
@AutoConfigureMockMvc
class AttendanceDormancyTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MemberRepository memberRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired RateLimiter rateLimiter;
    @Autowired AttendanceService attendanceService;
    @Autowired DormancyService dormancyService;

    @BeforeEach
    void setUp() {
        rateLimiter.clearAll();
    }

    @Test
    @DisplayName("벙: 시작 2시간 뒤 확정 참여자만 자동 출석 + 게임 메모 자동 추가, 다시 돌려도 중복 없음")
    void autoAttendMeetup() {
        LocalDate day = Times.today().minusDays(1);
        Member host = activeMember("pw123456");
        Member confirmed = activeMember("pw123456");
        Member pending = activeMember("pw123456");
        Long meetupId = meetup("카탄 정복", day, "14:00", host, confirmed, pending);

        attendanceService.processDue(LocalDateTime.of(day, LocalTime.of(15, 59)));
        assertThat(attendanceCount(meetupId)).isZero(); // 아직 2시간 안 됨

        attendanceService.processDue(LocalDateTime.of(day, LocalTime.of(16, 0)));
        assertThat(attendanceCount(meetupId)).isEqualTo(2); // 주최자 + 확정자 (대기자 제외)
        attendanceService.processDue(LocalDateTime.of(day, LocalTime.of(18, 0)));
        assertThat(attendanceCount(meetupId)).isEqualTo(2);

        assertThat(memberRepository.findById(confirmed.getId()).orElseThrow().getLastAttendedOn()).isEqualTo(day);
        assertThat(jdbc.queryForObject("select title from game_notes where member_id = ? and meetup_id = ?",
                String.class, confirmed.getId(), meetupId)).isEqualTo("카탄 정복");
        assertThat(jdbc.queryForObject("select count(*) from game_notes where member_id = ?", Integer.class,
                pending.getId())).isZero();
    }

    @Test
    @DisplayName("공식일정: 각자 등록한 시작 시간 + 2시간 뒤 출석")
    void autoAttendOfficial() {
        LocalDate day = Times.today().minusDays(2);
        Member m = activeMember("pw123456");
        Long sid = jdbc.queryForObject("insert into official_schedules (schedule_date) values (?) "
                + "on conflict (schedule_date) do update set schedule_date = excluded.schedule_date returning id",
                Long.class, day);
        jdbc.update("insert into official_participations (official_schedule_id, member_id, start_time, end_time) "
                + "values (?, ?, '19:00', '22:00')", sid, m.getId());

        attendanceService.processDue(LocalDateTime.of(day, LocalTime.of(20, 30)));
        assertThat(jdbc.queryForObject("select count(*) from attendances where member_id = ?", Integer.class, m.getId()))
                .isZero();
        attendanceService.processDue(LocalDateTime.of(day, LocalTime.of(21, 0)));
        assertThat(jdbc.queryForObject("select source_type from attendances where member_id = ?", String.class,
                m.getId())).isEqualTo("OFFICIAL");
    }

    @Test
    @DisplayName("노쇼: 같은 벙 출석자만 신고 → 관리자 확정 시 출석 취소·마지막 출석일 재계산")
    void noshowFlow() throws Exception {
        LocalDate day = Times.today().minusDays(1);
        Member a = activeMember("pw123456");
        Member b = activeMember("pw123456");
        Member outsider = activeMember("pw123456");
        Long meetupId = meetup("마피아", day, "13:00", a, b);
        attendanceService.processDue(LocalDateTime.of(day, LocalTime.of(23, 0)));

        String ta = token(a.getEmail(), "pw123456");
        mvc.perform(get("/api/attendances/context").param("type", "MEETUP").param("ref", meetupId.toString())
                        .header("Authorization", ta))
                .andExpect(jsonPath("$.attended").value(true)).andExpect(jsonPath("$.canReport").value(true))
                .andExpect(jsonPath("$.attendees[0].memberId").value(b.getId()));

        report(ta, meetupId, b.getId()).andExpect(status().isCreated());
        report(ta, meetupId, b.getId()).andExpect(status().isConflict());
        report(token(outsider.getEmail(), "pw123456"), meetupId, b.getId()).andExpect(status().isForbidden());
        report(ta, meetupId, a.getId()).andExpect(status().isBadRequest());

        String owner = ownerToken();
        String body = mvc.perform(get("/api/admin/noshow-reports").header("Authorization", owner))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long reportId = 0;
        for (var n : json.readTree(body)) {
            if (n.get("memberId").asLong() == b.getId()) {
                reportId = n.get("id").asLong();
            }
        }
        mvc.perform(patch("/api/admin/noshow-reports/" + reportId + "/accept").header("Authorization", owner))
                .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select canceled_at is not null from attendances where member_id = ? and source_id = ?",
                Boolean.class, b.getId(), meetupId)).isTrue();
        assertThat(memberRepository.findById(b.getId()).orElseThrow().getLastAttendedOn()).isNull();
        assertThat(jdbc.queryForObject("select count(*) from notifications where member_id = ? and type = 'ATTENDANCE_CANCELED'",
                Integer.class, b.getId())).isEqualTo(1);
    }

    @Test
    @DisplayName("휴면: 2주 전·1주 전 경고 → 30일 지나면 휴면(로그인 차단) → 해제 요청 → 관리자 승인 후 복구")
    void dormancyFlow() throws Exception {
        LocalDate today = Times.today();
        Member warn1 = activeMember("pw123456");
        Member warn2 = activeMember("pw123456");
        Member old = activeMember("pw123456");
        Member manager = activeMember("pw123456");
        manager.changeRole(Role.MANAGER);
        memberRepository.save(manager);
        setBase(warn1, today.minusDays(16)); // 남은 14일
        setBase(warn2, today.minusDays(25)); // 남은 5일
        setBase(old, today.minusDays(31));   // 기한 지남
        setBase(manager, today.minusDays(90)); // 방장·부방장은 제외

        dormancyService.check(today);
        dormancyService.check(today); // 같은 날 두 번 돌아도 경고는 한 번

        assertThat(warnings(warn1)).isEqualTo(1);
        assertThat(warnings(warn2)).isEqualTo(1);
        assertThat(memberStatus(old)).isEqualTo("DORMANT");
        assertThat(memberStatus(manager)).isEqualTo("ACTIVE");

        login(old.getEmail(), "pw123456").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("DORMANT"));
        release(old.getEmail(), "wrongpass").andExpect(status().isUnauthorized());
        release(old.getEmail(), "pw123456").andExpect(status().isOk());
        login(old.getEmail(), "pw123456").andExpect(jsonPath("$.code").value("DORMANT_REQUESTED"));

        String owner = ownerToken();
        mvc.perform(get("/api/admin/dormant").header("Authorization", owner))
                .andExpect(jsonPath("$[?(@.id == " + old.getId() + ")].releaseRequestedAt").isNotEmpty());
        mvc.perform(patch("/api/admin/members/" + old.getId() + "/reactivate").header("Authorization", owner))
                .andExpect(status().isOk());
        login(old.getEmail(), "pw123456").andExpect(status().isOk());
        assertThat(memberRepository.findById(old.getId()).orElseThrow().dormancyDeadline(30)).isEqualTo(today.plusDays(30));
    }

    @Test
    @DisplayName("보유 게임: 중복 정리 후 프로필에 공개 / 게임 메모: 본인만")
    void gamesAndNotes() throws Exception {
        Member a = activeMember("pw123456");
        Member b = activeMember("pw123456");
        String ta = token(a.getEmail(), "pw123456");
        String tb = token(b.getEmail(), "pw123456");

        mvc.perform(put("/api/me/games").header("Authorization", ta).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("games", List.of("카탄", " 카탄 ", "스플렌더", "Azul", "azul")))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/api/members/" + a.getId() + "/profile").header("Authorization", tb))
                .andExpect(jsonPath("$.ownedGames.length()").value(3));

        String note = mvc.perform(post("/api/me/notes").header("Authorization", ta).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("title", "테라포밍 마스", "content", "초반 경제 중요"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long noteId = json.readTree(note).get("id").asLong();
        mvc.perform(delete("/api/me/notes/" + noteId).header("Authorization", tb)).andExpect(status().isNotFound());
        mvc.perform(get("/api/me/notes").header("Authorization", tb)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete("/api/me/notes/" + noteId).header("Authorization", ta)).andExpect(status().isOk());
    }

    // ---------- 도우미 ----------

    private Long meetup(String title, LocalDate day, String start, Member host, Member... others) {
        Long id = jdbc.queryForObject("insert into meetups (category, title, meetup_date, start_time, end_time, capacity, "
                + "host_id, status) values ('PARTY', ?, ?, ?::time, '23:00', 8, ?, 'OPEN') returning id",
                Long.class, title, day, start, host.getId());
        jdbc.update("insert into meetup_participants (meetup_id, member_id, status) values (?, ?, 'CONFIRMED')",
                id, host.getId());
        for (int i = 0; i < others.length; i++) {
            // 마지막 사람은 대기(PENDING)로 넣어서 제외되는지 확인 (2명 이상일 때)
            String st = others.length >= 2 && i == others.length - 1 ? "PENDING" : "CONFIRMED";
            jdbc.update("insert into meetup_participants (meetup_id, member_id, status) values (?, ?, ?)",
                    id, others[i].getId(), st);
        }
        return id;
    }

    private int attendanceCount(Long meetupId) {
        return jdbc.queryForObject("select count(*) from attendances where source_type = 'MEETUP' and source_id = ?",
                Integer.class, meetupId);
    }

    private void setBase(Member m, LocalDate base) {
        jdbc.update("update members set activity_base_on = ?, last_attended_on = null, dormancy_warn_level = 0 where id = ?",
                base, m.getId());
    }

    private int warnings(Member m) {
        return jdbc.queryForObject("select count(*) from notifications where member_id = ? and type = 'DORMANCY_WARNING'",
                Integer.class, m.getId());
    }

    private String memberStatus(Member m) {
        return jdbc.queryForObject("select status from members where id = ?", String.class, m.getId());
    }

    private ResultActions report(String token, Long meetupId, Long target) throws Exception {
        return mvc.perform(post("/api/attendances/noshow").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("type", "MEETUP", "ref", meetupId.toString(),
                        "memberId", target, "reason", "안 왔어요"))));
    }

    private ResultActions release(String email, String pw) throws Exception {
        return mvc.perform(post("/api/auth/dormant-release").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", pw))));
    }

    private String unique() {
        return "a" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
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
