package com.ssb.scheduler.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.common.Rooms;
import com.ssb.scheduler.common.BirthYears;
import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.notification.NotificationType;
import com.ssb.scheduler.domain.official.OfficialParticipation;
import com.ssb.scheduler.domain.official.OfficialParticipationRepository;
import com.ssb.scheduler.domain.official.OfficialSchedule;
import com.ssb.scheduler.domain.official.OfficialScheduleRepository;
import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.web.dto.ScheduleDtos.GuestDto;
import com.ssb.scheduler.web.dto.ScheduleDtos.MyParticipation;
import com.ssb.scheduler.web.dto.ScheduleDtos.OfficialScheduleResponse;
import com.ssb.scheduler.web.dto.ScheduleDtos.ParticipationRequest;

import lombok.RequiredArgsConstructor;

/**
 * 공식일정: 회원 누구나 원하는 날짜·시간에 참여를 등록하는 자유 모임 (게임 제한 없음).
 * 알림 규칙
 *  - 참여 등록(그날 처음 등록) → 전체 회원
 *  - 참여 시간 수정 → 같은 날짜 참여자만
 *  - (보충) 참여 취소·방 번호 변경 → 같은 날짜 참여자만
 */
@Service
@RequiredArgsConstructor
@Transactional
public class OfficialService {

    private static final String[] DAYS = {"월", "화", "수", "목", "금", "토", "일"};

    private final OfficialScheduleRepository scheduleRepository;
    private final OfficialParticipationRepository participationRepository;
    private final MemberRepository memberRepository;
    private final NotificationService notificationService;
    private final OfficialGameService officialGameService;

    @Transactional(readOnly = true)
    public OfficialScheduleResponse day(LocalDate date, Long viewerId) {
        return toResponse(scheduleRepository.findByScheduleDate(date).orElse(null), date, viewerId);
    }

    /** 내 참여(+게스트) 저장. 그 날짜 공식일정이 없으면 자동으로 만든다 */
    public OfficialScheduleResponse saveParticipation(LocalDate date, Long memberId, ParticipationRequest req) {
        validateTimes(req.startTime(), req.endTime());
        if (date.isBefore(Times.today())) {
            throw ApiException.badRequest("지난 날짜에는 참여를 등록할 수 없습니다.");
        }
        checkNotPast(date, memberId, req);
        OfficialSchedule s = scheduleRepository.findByScheduleDate(date)
                .orElseGet(() -> scheduleRepository.save(new OfficialSchedule(date)));
        Member me = memberRepository.findById(memberId).orElseThrow(() -> ApiException.notFound("회원을 찾을 수 없습니다."));
        boolean existed = participationRepository.findAllWithMember(s.getId()).stream()
                .anyMatch(p -> !p.isGuest() && p.getMember().getId().equals(memberId));

        participationRepository.deleteMine(s.getId(), memberId);
        participationRepository.save(OfficialParticipation.self(s, me, req.startTime(), req.endTime()));
        if (req.guests() != null) {
            for (GuestDto g : req.guests()) {
                participationRepository.save(OfficialParticipation.guest(s, me, g.name().trim(),
                        BirthYears.toFullYearOrNull(g.birthYear()), g.gender(), req.startTime(), req.endTime()));
            }
        }
        participationRepository.flush();

        String body = describe(date, req.startTime(), req.endTime(), s.getRoom());
        if (!existed) {
            // 알림: 공식일정 참여 등록 → 같은 날짜 참여자 (전체 알림은 너무 잦아 제거)
            notificationService.notify(sameDayMemberIds(s), memberId, NotificationType.OFFICIAL_JOINED,
                    "📅 " + me.displayName() + "님이 공식일정에 참여해요", body, link(date));
        } else {
            // 알림: 참여 시간 수정 → 같은 날짜 참여자만
            notificationService.notify(sameDayMemberIds(s), memberId, NotificationType.OFFICIAL_UPDATED,
                    "✏️ " + me.displayName() + "님이 공식일정 시간을 바꿨어요", body, link(date));
        }
        return toResponse(s, date, memberId);
    }

    public void cancelParticipation(LocalDate date, Long memberId) {
        OfficialSchedule s = scheduleRepository.findByScheduleDate(date)
                .orElseThrow(() -> ApiException.badRequest("참여하지 않은 날짜입니다."));
        Member me = memberRepository.getReferenceById(memberId);
        participationRepository.deleteMine(s.getId(), memberId);
        officialGameService.clearMine(s, memberId); // 참여를 취소하면 가져올 게임도 지움
        participationRepository.flush();
        // (보충) 취소 → 같은 날짜 참여자만
        notificationService.notify(sameDayMemberIds(s), memberId, NotificationType.OFFICIAL_CANCELED,
                "👋 " + me.displayName() + "님이 공식일정 참여를 취소했어요",
                describe(date, null, null, s.getRoom()), link(date));
    }

    /** 방 번호 수정: 그날 참여자 또는 방장·부방장 */
    public OfficialScheduleResponse changeRoom(LocalDate date, AuthMember me, String room) {
        OfficialSchedule s = scheduleRepository.findByScheduleDate(date).orElse(null);
        boolean joined = s != null && sameDayMemberIds(s).contains(me.id());
        if (!joined && !me.isManager()) {
            throw ApiException.forbidden("그날 공식일정 참여자나 방장·부방장만 방 번호를 바꿀 수 있습니다.");
        }
        if (s == null) {
            s = scheduleRepository.save(new OfficialSchedule(date));
        }
        String value = Rooms.normalize(room);
        if (!Objects.equals(value, s.getRoom())) {
            s.changeRoom(value);
            notificationService.notify(sameDayMemberIds(s), me.id(), NotificationType.OFFICIAL_UPDATED,
                    value == null ? "🚪 공식일정 방 번호가 미정으로 바뀌었어요" : "🚪 공식일정 방 번호: " + Rooms.label(value),
                    describe(date, null, null, value), link(date));
        }
        return toResponse(s, date, me.id());
    }

    /** 그날 회원 본인으로 참여한 사람들 (게스트 제외) */
    private List<Long> sameDayMemberIds(OfficialSchedule s) {
        return participationRepository.findAllWithMember(s.getId()).stream()
                .filter(p -> !p.isGuest()).map(p -> p.getMember().getId()).distinct().toList();
    }

    OfficialScheduleResponse toResponse(OfficialSchedule s, LocalDate date, Long viewerId) {
        List<OfficialParticipation> all = s == null ? List.of() : participationRepository.findAllWithMember(s.getId());
        List<OfficialParticipation> mine = all.stream().filter(p -> p.getMember().getId().equals(viewerId)).toList();
        MyParticipation my = mine.stream().filter(p -> !p.isGuest()).findFirst()
                .map(self -> new MyParticipation(self.getStartTime(), self.getEndTime(),
                        mine.stream().filter(OfficialParticipation::isGuest)
                                .map(g -> new GuestDto(g.getGuestName(),
                                        g.getGuestBirthYear() == null ? null : g.getGuestBirthYear().intValue(),
                                        g.getGuestGender()))
                                .toList()))
                .orElse(null);
        Optional<LocalTime> first = all.stream().map(OfficialParticipation::getStartTime).min(Comparator.naturalOrder());
        Optional<LocalTime> last = all.stream().map(OfficialParticipation::getEndTime).max(Comparator.naturalOrder());
        return new OfficialScheduleResponse(s == null ? null : s.getId(), date, s == null ? null : s.getRoom(),
                all.size(), first.orElse(null), last.orElse(null), my);
    }

    static String describe(LocalDate date, LocalTime start, LocalTime end, String room) {
        StringBuilder sb = new StringBuilder()
                .append(date.getMonthValue()).append('/').append(date.getDayOfMonth())
                .append('(').append(DAYS[date.getDayOfWeek().getValue() - 1]).append(')');
        if (start != null && end != null) {
            sb.append(' ').append(start.toString(), 0, 5).append('~')
                    .append(end.toString().startsWith("23:59") ? "24:00" : end.toString().substring(0, 5));
        }
        sb.append(" · ").append(Rooms.label(room));
        return sb.toString();
    }

    private static String link(LocalDate date) {
        return "/calendar?date=" + date;
    }

    /**
     * 오늘 참여 시간 확인
     * - 끝나는 시간이 이미 지났으면 거절
     * - 시작 시간이 지났으면 거절. 단 이미 참여 중이고 시작 시간을 그대로 두면(끝나는 시간·게스트만 바꾸면) 허용
     */
    private void checkNotPast(LocalDate date, Long memberId, ParticipationRequest req) {
        if (!date.equals(Times.today())) {
            return;
        }
        java.time.LocalDateTime now = Times.now();
        LocalTime nowTime = now.toLocalTime();
        if (!req.endTime().isAfter(nowTime)) {
            throw ApiException.badRequest("이미 끝난 시간이에요. 끝나는 시간을 지금(" + Times.hhmm(now) + ") 이후로 골라 주세요.");
        }
        Optional<LocalTime> myStart = scheduleRepository.findByScheduleDate(date)
                .flatMap(s -> participationRepository.findAllWithMember(s.getId()).stream()
                        .filter(p -> !p.isGuest() && p.getMember().getId().equals(memberId))
                        .map(OfficialParticipation::getStartTime)
                        .findFirst());
        boolean startChanged = myStart.isEmpty() || !myStart.get().equals(req.startTime());
        if (startChanged && req.startTime().isBefore(nowTime)) {
            throw ApiException.badRequest("이미 지난 시간이에요. 시작 시간을 지금(" + Times.hhmm(now) + ") 이후로 골라 주세요.");
        }
    }

    static void validateTimes(LocalTime start, LocalTime end) {
        if (!start.isBefore(end)) {
            throw ApiException.badRequest("끝나는 시간은 시작 시간보다 늦어야 합니다. (자정까지는 23:59로 입력)");
        }
    }
}
