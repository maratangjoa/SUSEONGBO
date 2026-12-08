package com.ssb.scheduler.service;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.attendance.Attendance;
import com.ssb.scheduler.domain.attendance.AttendanceRepository;
import com.ssb.scheduler.domain.attendance.AttendanceSource;
import com.ssb.scheduler.domain.attendance.NoshowReport;
import com.ssb.scheduler.domain.attendance.NoshowReportRepository;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.notification.NotificationType;
import com.ssb.scheduler.domain.official.OfficialScheduleRepository;
import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.web.dto.AttendanceDtos.AttendanceItem;
import com.ssb.scheduler.web.dto.AttendanceDtos.AttendeeItem;
import com.ssb.scheduler.web.dto.AttendanceDtos.AttendanceContext;
import com.ssb.scheduler.web.dto.AttendanceDtos.NoshowReportItem;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 출석 = 벙(확정 참여)·공식일정 참여 후 시작 2시간이 지나면 자동 기록.
 * 노쇼: 같은 일정 참석자가 신고 → 방장·부방장이 확정하면 출석 취소.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AttendanceService {

    /** 시작 후 이 시간이 지나면 출석 처리 */
    static final int AUTO_HOURS = 2;
    /** 서버가 잠시 꺼져 있었어도 놓치지 않게 며칠 전 일정까지 확인 */
    private static final int LOOKBACK_DAYS = 3;
    /** 일정 날짜로부터 이 기간 안에만 노쇼 신고 가능 */
    static final int REPORT_DAYS = 7;

    private final JdbcTemplate jdbc;
    private final AttendanceRepository attendanceRepository;
    private final NoshowReportRepository reportRepository;
    private final MemberRepository memberRepository;
    private final OfficialScheduleRepository officialScheduleRepository;
    private final NotificationService notificationService;

    /** 10분마다: 시작 2시간이 지난 벙·공식일정 참여자를 출석 처리 */
    @Scheduled(cron = "0 */10 * * * *", zone = "Asia/Seoul")
    public void autoAttendJob() {
        int n = processDue(LocalDateTime.now(Times.SEOUL));
        if (n > 0) {
            log.info("자동 출석 {}건", n);
        }
    }

    /** now(서울 시각) 기준 처리. 새로 기록한 출석 수를 돌려준다 (테스트에서 직접 호출) */
    public int processDue(LocalDateTime nowSeoul) {
        Timestamp cutoff = Timestamp.valueOf(nowSeoul.minusHours(AUTO_HOURS));
        Date since = Date.valueOf(nowSeoul.toLocalDate().minusDays(LOOKBACK_DAYS));

        // 벙: 확정된 본인 참여(게스트 제외), 취소된 벙 제외, 활동 중인 회원만
        List<Object[]> meetupRows = jdbc.query("""
                INSERT INTO attendances (member_id, source_type, source_id, attended_on, title)
                SELECT p.member_id, 'MEETUP', m.id, m.meetup_date, left(m.title, 120)
                FROM meetup_participants p
                JOIN meetups m ON m.id = p.meetup_id
                JOIN members mb ON mb.id = p.member_id
                WHERE p.guest_name IS NULL AND p.status = 'CONFIRMED' AND m.status <> 'CANCELED'
                  AND mb.status = 'ACTIVE'
                  AND m.meetup_date >= ? AND (m.meetup_date + m.start_time) <= ?
                ON CONFLICT (member_id, source_type, source_id) DO NOTHING
                RETURNING member_id, source_id, attended_on, title
                """, (rs, i) -> new Object[] { rs.getLong(1), rs.getLong(2), rs.getDate(3).toLocalDate(), rs.getString(4) },
                since, cutoff);

        // 공식일정: 본인 참여(게스트 제외), 각자 등록한 시작 시간 기준
        List<Object[]> officialRows = jdbc.query("""
                INSERT INTO attendances (member_id, source_type, source_id, attended_on, title)
                SELECT p.member_id, 'OFFICIAL', s.id, s.schedule_date, '공식일정 ' || to_char(s.schedule_date, 'MM/DD')
                FROM official_participations p
                JOIN official_schedules s ON s.id = p.official_schedule_id
                JOIN members mb ON mb.id = p.member_id
                WHERE p.guest_name IS NULL AND mb.status = 'ACTIVE'
                  AND s.schedule_date >= ? AND (s.schedule_date + p.start_time) <= ?
                ON CONFLICT (member_id, source_type, source_id) DO NOTHING
                RETURNING member_id, source_id, attended_on, title
                """, (rs, i) -> new Object[] { rs.getLong(1), rs.getLong(2), rs.getDate(3).toLocalDate(), rs.getString(4) },
                since, cutoff);

        for (Object[] r : meetupRows) {
            touchMember((Long) r[0], (LocalDate) r[2]);
            // 게임 메모 자동 추가 (벙 제목으로, 같은 벙은 한 번만)
            jdbc.update("""
                    INSERT INTO game_notes (member_id, title, played_on, meetup_id)
                    VALUES (?, left(?, 100), ?, ?)
                    ON CONFLICT (member_id, meetup_id) WHERE meetup_id IS NOT NULL DO NOTHING
                    """, r[0], r[3], Date.valueOf((LocalDate) r[2]), r[1]);
        }
        for (Object[] r : officialRows) {
            touchMember((Long) r[0], (LocalDate) r[2]);
        }
        return meetupRows.size() + officialRows.size();
    }

    private void touchMember(Long memberId, LocalDate date) {
        memberRepository.findById(memberId).ifPresent(m -> m.recordAttendance(date));
    }

    // ---------------- 노쇼 신고 (회원) ----------------

    /** 일정 화면용: 내가 출석했는지, 신고할 수 있는 참석자 목록 */
    @Transactional(readOnly = true)
    public AttendanceContext context(AuthMember me, AttendanceSource type, String ref) {
        Long sourceId = resolveSource(type, ref);
        if (sourceId == null) {
            return new AttendanceContext(false, false, List.of());
        }
        List<Attendance> all = attendanceRepository.findBySource(type, sourceId);
        Attendance mine = all.stream().filter(a -> a.getMember().getId().equals(me.id())).findFirst().orElse(null);
        boolean attended = mine != null && !mine.isCanceled();
        boolean canReport = attended && withinReportWindow(mine.getAttendedOn());
        Set<Long> reported = canReport
                ? new HashSet<>(reportRepository.findReportedAttendanceIds(me.id(),
                        all.stream().map(Attendance::getId).toList()))
                : Set.of();
        List<AttendeeItem> attendees = all.stream()
                .filter(a -> !a.getMember().getId().equals(me.id()))
                .map(a -> new AttendeeItem(a.getMember().getId(), a.getMember().getName(), a.isCanceled(),
                        reported.contains(a.getId())))
                .toList();
        return new AttendanceContext(attended, canReport, attendees);
    }

    public void report(AuthMember me, AttendanceSource type, String ref, Long targetMemberId, String reason) {
        Long sourceId = resolveSource(type, ref);
        if (sourceId == null) {
            throw ApiException.notFound("일정을 찾을 수 없습니다.");
        }
        if (me.id().equals(targetMemberId)) {
            throw ApiException.badRequest("본인은 신고할 수 없습니다.");
        }
        Attendance mine = attendanceRepository.findByMemberIdAndSourceTypeAndSourceId(me.id(), type, sourceId)
                .filter(a -> !a.isCanceled())
                .orElseThrow(() -> ApiException.forbidden("이 일정에 출석한 사람만 신고할 수 있습니다."));
        if (!withinReportWindow(mine.getAttendedOn())) {
            throw ApiException.badRequest("일정 후 " + REPORT_DAYS + "일이 지나 신고할 수 없습니다.");
        }
        Attendance target = attendanceRepository.findByMemberIdAndSourceTypeAndSourceId(targetMemberId, type, sourceId)
                .orElseThrow(() -> ApiException.notFound("출석 기록이 없는 회원입니다."));
        if (target.isCanceled()) {
            throw ApiException.conflict("이미 출석이 취소된 회원입니다.");
        }
        if (reportRepository.existsByAttendanceIdAndReporterId(target.getId(), me.id())) {
            throw ApiException.conflict("이미 신고했어요. 방장·부방장이 확인 중입니다.");
        }
        String r = reason == null || reason.isBlank() ? null : reason.trim();
        reportRepository.save(new NoshowReport(target, memberRepository.getReferenceById(me.id()), r));
        notificationService.notify(memberRepository.findManagerIds(), me.id(), NotificationType.NOSHOW_REPORTED,
                "🚩 노쇼 신고가 들어왔어요",
                target.getMember().getName() + " · " + target.getTitle() + " (" + target.getAttendedOn() + ")",
                "/admin/attendance");
    }

    private boolean withinReportWindow(LocalDate attendedOn) {
        return !Times.today().isAfter(attendedOn.plusDays(REPORT_DAYS));
    }

    /** MEETUP → 벙 id, OFFICIAL → 날짜(YYYY-MM-DD)로 공식일정 id */
    private Long resolveSource(AttendanceSource type, String ref) {
        try {
            if (type == AttendanceSource.MEETUP) {
                return Long.valueOf(ref);
            }
            return officialScheduleRepository.findByScheduleDate(LocalDate.parse(ref))
                    .map(s -> s.getId()).orElse(null);
        } catch (RuntimeException e) {
            throw ApiException.badRequest("일정 정보가 올바르지 않습니다.");
        }
    }

    // ---------------- 관리자 ----------------

    @Transactional(readOnly = true)
    public List<NoshowReportItem> reports() {
        return reportRepository.findForAdmin(PageRequest.of(0, 80)).stream()
                .map(r -> {
                    Attendance a = r.getAttendance();
                    return new NoshowReportItem(r.getId(), r.getStatus().name(), a.getId(), a.getMember().getId(),
                            a.getMember().getName(), a.getTitle(), a.getSourceType(), a.getAttendedOn(),
                            r.getReporter() == null ? "(탈퇴 회원)" : r.getReporter().getName(), r.getReason(),
                            r.getCreatedAt(), a.isCanceled());
                })
                .toList();
    }

    /** 신고 확정: 출석 취소 + 같은 출석의 다른 대기 신고도 함께 확정 */
    public void acceptReport(AuthMember manager, Long reportId) {
        NoshowReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> ApiException.notFound("신고를 찾을 수 없습니다."));
        Member by = memberRepository.getReferenceById(manager.id());
        for (NoshowReport r : reportRepository.findByAttendanceIdAndStatus(report.getAttendance().getId(),
                NoshowReport.Status.PENDING)) {
            r.decide(NoshowReport.Status.ACCEPTED, by);
        }
        cancel(manager, report.getAttendance().getId());
    }

    public void dismissReport(AuthMember manager, Long reportId) {
        NoshowReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> ApiException.notFound("신고를 찾을 수 없습니다."));
        if (report.getStatus() != NoshowReport.Status.PENDING) {
            throw ApiException.conflict("이미 처리된 신고입니다.");
        }
        report.decide(NoshowReport.Status.DISMISSED, memberRepository.getReferenceById(manager.id()));
    }

    @Transactional(readOnly = true)
    public List<AttendanceItem> memberAttendances(Long memberId) {
        return attendanceRepository.findTop50ByMemberIdOrderByAttendedOnDescIdDesc(memberId).stream()
                .map(a -> new AttendanceItem(a.getId(), a.getSourceType(), a.getSourceId(), a.getTitle(),
                        a.getAttendedOn(), a.isCanceled()))
                .toList();
    }

    /** 출석 취소 (노쇼 처리) → 마지막 출석일 다시 계산, 본인에게 알림 */
    public void cancel(AuthMember manager, Long attendanceId) {
        Attendance a = attendanceRepository.findById(attendanceId)
                .orElseThrow(() -> ApiException.notFound("출석 기록을 찾을 수 없습니다."));
        if (a.isCanceled()) {
            return;
        }
        a.cancel(memberRepository.getReferenceById(manager.id()));
        attendanceRepository.flush();
        Member m = a.getMember();
        m.resetLastAttended(attendanceRepository.findLastAttendedOn(m.getId()));
        notificationService.notifyOne(m.getId(), NotificationType.ATTENDANCE_CANCELED, "출석이 취소되었어요",
                a.getTitle() + " (" + a.getAttendedOn() + ") 출석이 노쇼로 처리되었어요. 문의는 방장·부방장에게 해 주세요.",
                "/me/attendance");
    }

    /** 잘못 취소한 출석 되돌리기 */
    public void restore(Long attendanceId) {
        Attendance a = attendanceRepository.findById(attendanceId)
                .orElseThrow(() -> ApiException.notFound("출석 기록을 찾을 수 없습니다."));
        if (!a.isCanceled()) {
            return;
        }
        a.restore();
        attendanceRepository.flush();
        Member m = a.getMember();
        m.resetLastAttended(attendanceRepository.findLastAttendedOn(m.getId()));
    }

    /** 내 출석 기록 */
    @Transactional(readOnly = true)
    public List<AttendanceItem> mine(Long memberId) {
        return memberAttendances(memberId);
    }
}
