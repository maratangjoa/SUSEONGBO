package com.ssb.scheduler.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.common.BirthYears;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.notification.NotificationType;
import com.ssb.scheduler.domain.official.OfficialParticipation;
import com.ssb.scheduler.domain.official.OfficialParticipationRepository;
import com.ssb.scheduler.domain.official.OfficialSchedule;
import com.ssb.scheduler.domain.official.OfficialScheduleRepository;
import com.ssb.scheduler.web.dto.ScheduleDtos.GuestDto;
import com.ssb.scheduler.web.dto.ScheduleDtos.MyParticipation;
import com.ssb.scheduler.web.dto.ScheduleDtos.OfficialScheduleRequest;
import com.ssb.scheduler.web.dto.ScheduleDtos.OfficialScheduleResponse;
import com.ssb.scheduler.web.dto.ScheduleDtos.ParticipationRequest;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class OfficialService {

    private final OfficialScheduleRepository scheduleRepository;
    private final OfficialParticipationRepository participationRepository;
    private final MemberRepository memberRepository;
    private final NotificationService notificationService;

    public OfficialScheduleResponse create(Long creatorId, OfficialScheduleRequest req) {
        validateTimes(req.startTime(), req.endTime());
        if (scheduleRepository.existsByScheduleDate(req.date())) {
            throw ApiException.conflict("이 날짜에는 이미 공식 일정이 있습니다.");
        }
        OfficialSchedule s = new OfficialSchedule(req.date(), titleOrDefault(req.title()), req.startTime(),
                req.endTime(), req.room(), req.memo(), memberRepository.getReferenceById(creatorId));
        scheduleRepository.save(s);
        // 알림 ②: 공식 일정 등록 → 전체 회원
        notificationService.notifyAllActive(creatorId, NotificationType.OFFICIAL_CREATED,
                "📅 공식 일정이 열렸어요", describe(s), "/calendar?date=" + s.getScheduleDate());
        return toResponse(s, creatorId);
    }

    public OfficialScheduleResponse update(Long id, Long viewerId, OfficialScheduleRequest req) {
        validateTimes(req.startTime(), req.endTime());
        OfficialSchedule s = find(id);
        if (!s.getScheduleDate().equals(req.date())) {
            throw ApiException.badRequest("날짜는 바꿀 수 없습니다. 삭제 후 다시 등록해 주세요.");
        }
        s.update(titleOrDefault(req.title()), req.startTime(), req.endTime(), req.room(), req.memo());
        // 알림 ②: 공식 일정 수정 → 그 날짜 공식 일정에 참여한 사람만
        List<Long> joined = participationRepository.findAllWithMember(s.getId()).stream()
                .filter(p -> !p.isGuest()).map(p -> p.getMember().getId()).toList();
        notificationService.notify(joined, viewerId, NotificationType.OFFICIAL_UPDATED,
                "✏️ 참여한 공식 일정이 변경됐어요", describe(s), "/calendar?date=" + s.getScheduleDate());
        return toResponse(s, viewerId);
    }

    /** 방 번호만 수정 → 그날 정모 참여자에게 알림 */
    public OfficialScheduleResponse changeRoom(Long id, Long viewerId, String room) {
        OfficialSchedule s = find(id);
        String value = room == null || room.isBlank() ? null : room.trim();
        if (java.util.Objects.equals(value, s.getRoom())) {
            return toResponse(s, viewerId);
        }
        s.changeRoom(value);
        List<Long> joined = participationRepository.findAllWithMember(s.getId()).stream()
                .filter(p -> !p.isGuest()).map(p -> p.getMember().getId()).toList();
        notificationService.notify(joined, viewerId, NotificationType.OFFICIAL_UPDATED,
                value == null ? "🚪 정모 방 번호가 미정으로 바뀌었어요" : "🚪 정모 방 번호가 정해졌어요: " + value,
                describe(s), "/calendar?date=" + s.getScheduleDate());
        return toResponse(s, viewerId);
    }

    public void delete(Long id) {
        scheduleRepository.delete(find(id));
    }

    @Transactional(readOnly = true)
    public Optional<OfficialScheduleResponse> findByDate(LocalDate date, Long viewerId) {
        return scheduleRepository.findByScheduleDate(date).map(s -> toResponse(s, viewerId));
    }

    /** 내 참여(+게스트) 저장. 기존 내 참여는 지우고 새로 저장 */
    public OfficialScheduleResponse saveParticipation(Long scheduleId, Long memberId, ParticipationRequest req) {
        validateTimes(req.startTime(), req.endTime());
        OfficialSchedule s = find(scheduleId);
        Member me = memberRepository.getReferenceById(memberId);

        participationRepository.deleteMine(scheduleId, memberId);
        participationRepository.save(OfficialParticipation.self(s, me, req.startTime(), req.endTime()));
        if (req.guests() != null) {
            for (GuestDto g : req.guests()) {
                participationRepository.save(OfficialParticipation.guest(s, me, g.name().trim(),
                        BirthYears.toFullYearOrNull(g.birthYear()), g.gender(),
                        req.startTime(), req.endTime()));
            }
        }
        participationRepository.flush();
        return toResponse(s, memberId);
    }

    public void cancelParticipation(Long scheduleId, Long memberId) {
        find(scheduleId);
        participationRepository.deleteMine(scheduleId, memberId);
    }

    OfficialScheduleResponse toResponse(OfficialSchedule s, Long viewerId) {
        List<OfficialParticipation> all = participationRepository.findAllWithMember(s.getId());
        List<OfficialParticipation> mine = all.stream().filter(p -> p.getMember().getId().equals(viewerId)).toList();
        MyParticipation my = mine.stream().filter(p -> !p.isGuest()).findFirst()
                .map(self -> new MyParticipation(self.getStartTime(), self.getEndTime(),
                        mine.stream().filter(OfficialParticipation::isGuest)
                                .map(g -> new GuestDto(g.getGuestName(),
                                        g.getGuestBirthYear() == null ? null : g.getGuestBirthYear().intValue(),
                                        g.getGuestGender()))
                                .toList()))
                .orElse(null);
        return new OfficialScheduleResponse(s.getId(), s.getScheduleDate(), s.getTitle(), s.getStartTime(),
                s.getEndTime(), s.getRoom(), s.getMemo(), all.size(), my);
    }

    private static String describe(OfficialSchedule s) {
        return s.getTitle() + " · " + s.getScheduleDate().getMonthValue() + "/" + s.getScheduleDate().getDayOfMonth()
                + " " + s.getStartTime().toString().substring(0, 5) + "~"
                + (s.getEndTime().toString().startsWith("23:59") ? "24:00" : s.getEndTime().toString().substring(0, 5))
                + (s.getRoom() == null ? " · 방 미정" : " · " + s.getRoom());
    }

    private OfficialSchedule find(Long id) {
        return scheduleRepository.findById(id).orElseThrow(() -> ApiException.notFound("공식 일정을 찾을 수 없습니다."));
    }

    private static String titleOrDefault(String title) {
        return title == null || title.isBlank() ? "공식 일정" : title.trim();
    }

    static void validateTimes(LocalTime start, LocalTime end) {
        if (!start.isBefore(end)) {
            throw ApiException.badRequest("종료 시간은 시작 시간보다 늦어야 합니다. (자정을 넘기는 일정은 23:59로 입력)");
        }
    }
}
