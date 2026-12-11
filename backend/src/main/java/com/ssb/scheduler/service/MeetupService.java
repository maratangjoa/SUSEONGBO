package com.ssb.scheduler.service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.common.Rooms;
import com.ssb.scheduler.common.BirthYears;
import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.meetup.Meetup;
import com.ssb.scheduler.domain.meetup.MeetupParticipant;
import com.ssb.scheduler.domain.meetup.MeetupRepository;
import com.ssb.scheduler.domain.meetup.MeetupStatus;
import com.ssb.scheduler.domain.meetup.ParticipantStatus;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.notification.NotificationType;
import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.web.dto.ScheduleDtos.GuestDto;
import com.ssb.scheduler.web.dto.ScheduleDtos.MeetupRequest;
import com.ssb.scheduler.web.dto.ScheduleDtos.MeetupResponse;
import com.ssb.scheduler.web.dto.ScheduleDtos.ParticipantDto;
import com.ssb.scheduler.web.dto.ScheduleDtos.PersonDto;

import lombok.RequiredArgsConstructor;

/**
 * 개별 일정(벙).
 * 참여 방식: 신청 → '참여 신청 대기' → 주최자(또는 방장·운영진) 승인 → 확정.
 * 정원·남은 자리는 확정 인원 기준.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class MeetupService {

    /** 마감 일정 탭에서 보여줄 과거 범위 */
    private static final int CLOSED_PAST_DAYS = 60;
    private static final int MAX_GUESTS_PER_MEMBER = 5;

    private final MeetupRepository meetupRepository;
    private final MemberRepository memberRepository;
    private final NotificationService notificationService;

    /** tab: open(모집 중) / closed(마감), sort: date(가까운 순) / recent(최신 등록순) */
    @Transactional(readOnly = true)
    public List<MeetupResponse> list(String tab, String sort, Long viewerId) {
        LocalDate today = Times.today();
        boolean open = !"closed".equals(tab);
        List<Meetup> meetups = meetupRepository
                .findActiveInRange(open ? today : today.minusDays(CLOSED_PAST_DAYS), today.plusYears(1)).stream()
                .filter(m -> m.isRecruiting(Times.now()) == open)
                .toList();

        Comparator<Meetup> byDate = Comparator.comparing(Meetup::getMeetupDate).thenComparing(Meetup::getStartTime);
        Comparator<Meetup> order = "recent".equals(sort)
                ? Comparator.comparing(Meetup::getCreatedAt).reversed()
                : (open ? byDate : byDate.reversed());
        return meetups.stream().sorted(order).map(m -> toResponse(m, viewerId, today)).toList();
    }

    @Transactional(readOnly = true)
    public long countRecruiting() {
        LocalDate today = Times.today();
        return meetupRepository.findActiveInRange(today, today.plusYears(1)).stream()
                .filter(m -> m.isRecruiting(Times.now())).count();
    }

    @Transactional(readOnly = true)
    public long countClosed() {
        LocalDate today = Times.today();
        return meetupRepository.findActiveInRange(today.minusDays(CLOSED_PAST_DAYS), today.plusYears(1)).stream()
                .filter(m -> !m.isRecruiting(Times.now())).count();
    }

    @Transactional(readOnly = true)
    public MeetupResponse get(Long id, Long viewerId) {
        return toResponse(find(id), viewerId, Times.today());
    }

    public MeetupResponse create(Long hostId, MeetupRequest req) {
        OfficialService.validateTimes(req.startTime(), req.endTime());
        if (req.date().isBefore(Times.today())) {
            throw ApiException.badRequest("지난 날짜에는 일정을 만들 수 없습니다.");
        }
        checkNotPast(req.date(), req.startTime(), "이미 지난 시간에는 벙을 만들 수 없어요.");
        Member host = memberRepository.getReferenceById(hostId);
        Meetup meetup = new Meetup(req.category(), req.title().trim(), blankToNull(req.gmName()), req.date(),
                req.startTime(), req.endTime(), Rooms.normalize(req.room()), req.capacity().shortValue(),
                req.description(), host);
        // 주최자는 자동으로 확정 참여자에 포함
        meetup.addParticipant(MeetupParticipant.self(meetup, host, ParticipantStatus.CONFIRMED));
        meetupRepository.save(meetup);
        // 알림 ①: 새 벙 등록 → 전체 회원
        notificationService.notifyAllActive(hostId, NotificationType.MEETUP_CREATED,
                "🎲 새 벙이 열렸어요", label(meetup) + " · " + whenText(meetup), link(meetup));
        return toResponse(meetup, hostId, Times.today());
    }

    public MeetupResponse update(Long id, AuthMember me, MeetupRequest req) {
        OfficialService.validateTimes(req.startTime(), req.endTime());
        Meetup meetup = findForUpdate(id);
        checkHostOrManager(meetup, me);
        if (req.capacity() < meetup.participantCount()) {
            throw ApiException.badRequest("현재 확정 인원(" + meetup.participantCount() + "명)보다 적게 줄일 수 없습니다.");
        }
        // 날짜·시작 시간을 바꿀 때만 확인 (시작한 벙도 방 번호·설명 수정은 가능)
        if (!req.date().equals(meetup.getMeetupDate()) || !req.startTime().equals(meetup.getStartTime())) {
            checkNotPast(req.date(), req.startTime(), "이미 지난 시간으로 바꿀 수 없어요.");
        }
        meetup.update(req.category(), req.title().trim(), blankToNull(req.gmName()), req.date(), req.startTime(),
                req.endTime(), Rooms.normalize(req.room()), req.capacity().shortValue(), req.description());
        // 알림 ①: 벙 수정 → 참여 확정된 사람만
        notificationService.notify(confirmedMemberIds(meetup), me.id(), NotificationType.MEETUP_UPDATED,
                "✏️ 참여 중인 벙이 수정됐어요", label(meetup) + " · " + whenText(meetup), link(meetup));
        return toResponse(meetup, me.id(), Times.today());
    }

    public void delete(Long id, AuthMember me) {
        Meetup meetup = find(id);
        checkHostOrManager(meetup, me);
        // (보충) 삭제 시 확정 참여자에게 취소 알림
        notificationService.notify(confirmedMemberIds(meetup), me.id(), NotificationType.MEETUP_CANCELED,
                "🚫 참여 중인 벙이 취소됐어요", label(meetup) + " · " + whenText(meetup), "/meetups");
        meetupRepository.delete(meetup);
    }

    public MeetupResponse changeStatus(Long id, AuthMember me, MeetupStatus status) {
        Meetup meetup = find(id);
        checkHostOrManager(meetup, me);
        meetup.changeStatus(status);
        return toResponse(meetup, me.id(), Times.today());
    }

    /** 방 번호만 수정 (주최자·방장·부방장) → 참여 확정자에게 알림 */
    public MeetupResponse changeRoom(Long id, AuthMember me, String room) {
        Meetup meetup = find(id);
        checkHostOrManager(meetup, me);
        String value = Rooms.normalize(room);
        if (java.util.Objects.equals(value, meetup.getRoom())) {
            return toResponse(meetup, me.id(), Times.today());
        }
        meetup.changeRoom(value);
        notificationService.notify(confirmedMemberIds(meetup), me.id(), NotificationType.MEETUP_UPDATED,
                value == null ? "🚪 벙 방 번호가 미정으로 바뀌었어요" : "🚪 벙 방 번호가 정해졌어요: " + Rooms.label(value),
                label(meetup) + " · " + whenText(meetup), link(meetup));
        return toResponse(meetup, me.id(), Times.today());
    }

    /** 참여 신청 → 대기 목록에 등록 */
    public MeetupResponse join(Long id, Long memberId) {
        LocalDate today = Times.today();
        Meetup meetup = findForUpdate(id);
        if (meetup.hasStarted(Times.now())) {
            throw ApiException.badRequest("이미 시작한 벙에는 참여할 수 없어요.");
        }
        if (!meetup.isRecruiting(Times.now())) {
            throw ApiException.badRequest("모집이 마감된 일정입니다.");
        }
        if (meetup.hasMember(memberId)) {
            throw ApiException.conflict("이미 신청했거나 참여 중인 일정입니다.");
        }
        Member applicant = memberRepository.getReferenceById(memberId);
        meetup.addParticipant(MeetupParticipant.self(meetup, applicant, ParticipantStatus.PENDING));
        meetupRepository.flush();
        // (보충) 새 참여 신청 → 주최자
        if (meetup.getHost() != null) notificationService.notifyOne(meetup.getHost().getId(), NotificationType.MEETUP_APPLIED,
                "🙋 새 참여 신청이 있어요", applicant.displayName() + "님 · " + label(meetup), link(meetup));
        return toResponse(meetup, memberId, today);
    }

    /** 신청 취소 또는 참여 취소 (본인 + 본인이 데려온 게스트 모두) */
    public MeetupResponse leave(Long id, Long memberId) {
        Meetup meetup = findForUpdate(id);
        if (meetup.isHost(memberId)) {
            throw ApiException.badRequest("주최자는 참여 취소 대신 일정을 삭제하거나 마감해 주세요.");
        }
        if (!meetup.hasMember(memberId)) {
            throw ApiException.badRequest("신청하지 않은 일정입니다.");
        }
        meetup.removeMemberAndGuests(memberId);
        meetupRepository.flush();
        return toResponse(meetup, memberId, Times.today());
    }

    /** 확정된 참여자가 본인 게스트 추가. 주최자의 게스트는 바로 확정, 그 외는 승인 대기 */
    public MeetupResponse addGuest(Long id, Long memberId, GuestDto guest) {
        LocalDate today = Times.today();
        Meetup meetup = findForUpdate(id);
        if (meetup.hasStarted(Times.now()) || meetup.getStatus() != MeetupStatus.OPEN) {
            throw ApiException.badRequest("모집 중인 일정에만 게스트를 추가할 수 있습니다.");
        }
        if (!meetup.isConfirmedMember(memberId)) {
            throw ApiException.forbidden("확정된 참여자만 게스트를 추가할 수 있습니다.");
        }
        long myGuests = meetup.getParticipants().stream()
                .filter(p -> p.isGuest() && p.getMember().getId().equals(memberId)).count();
        if (myGuests >= MAX_GUESTS_PER_MEMBER) {
            throw ApiException.badRequest("게스트는 " + MAX_GUESTS_PER_MEMBER + "명까지 추가할 수 있습니다.");
        }
        boolean byHost = meetup.isHost(memberId);
        if (byHost && meetup.remaining() < 1) {
            throw ApiException.badRequest("남은 자리가 없습니다.");
        }
        meetup.addParticipant(MeetupParticipant.guest(meetup, memberRepository.getReferenceById(memberId),
                guest.name().trim(), BirthYears.toFullYearOrNull(guest.birthYear()), guest.gender(),
                byHost ? ParticipantStatus.CONFIRMED : ParticipantStatus.PENDING));
        meetupRepository.flush();
        return toResponse(meetup, memberId, today);
    }

    /** 참여 신청 승인 (주최자 또는 방장·운영진) */
    public MeetupResponse approve(Long id, Long participantId, AuthMember me) {
        Meetup meetup = findForUpdate(id);
        checkHostOrManager(meetup, me);
        MeetupParticipant p = findParticipant(meetup, participantId);
        if (p.isConfirmed()) {
            throw ApiException.badRequest("이미 확정된 참여자입니다.");
        }
        if (p.isGuest() && !meetup.isConfirmedMember(p.getMember().getId())) {
            throw ApiException.badRequest("게스트를 초대한 회원을 먼저 승인해 주세요.");
        }
        if (meetup.remaining() < 1) {
            throw ApiException.badRequest("정원이 모두 찼습니다. 모집 인원을 늘리거나 다른 신청을 거절해 주세요.");
        }
        p.confirm();
        notifyDecision(meetup, p, true, me);
        return toResponse(meetup, me.id(), Times.today());
    }

    /** 참여 신청 거절. 회원 본인 신청을 거절하면 그 회원의 대기 중 게스트도 함께 삭제 */
    public MeetupResponse reject(Long id, Long participantId, AuthMember me) {
        Meetup meetup = findForUpdate(id);
        checkHostOrManager(meetup, me);
        MeetupParticipant p = findParticipant(meetup, participantId);
        if (p.isConfirmed()) {
            throw ApiException.badRequest("확정된 참여자는 거절할 수 없습니다.");
        }
        notifyDecision(meetup, p, false, me);
        if (p.isGuest()) {
            meetup.removeParticipant(p);
        } else {
            meetup.removeMemberAndGuests(p.getMember().getId());
        }
        meetupRepository.flush();
        return toResponse(meetup, me.id(), Times.today());
    }

    /**
     * 알림 ③: 참여 승인/거절 → 신청자(게스트면 초대한 회원)와 주최자 각각.
     * 주최자 본인이 처리했다면 주최자에게는 보내지 않음(본인 행동이므로).
     */
    private void notifyDecision(Meetup meetup, MeetupParticipant p, boolean approved, AuthMember decider) {
        Member applicant = p.getMember();
        String who = p.isGuest() ? p.getGuestName() + "(게스트)" : applicant.displayName();
        NotificationType type = approved ? NotificationType.MEETUP_APPROVED : NotificationType.MEETUP_REJECTED;
        notificationService.notifyOne(applicant.getId(), type,
                approved ? "✅ 벙 참여가 확정됐어요" : "😢 벙 참여 신청이 거절됐어요",
                (p.isGuest() ? who + " · " : "") + label(meetup) + " · " + whenText(meetup), link(meetup));
        Long hostId = meetup.getHost() == null ? null : meetup.getHost().getId();
        if (hostId != null && !hostId.equals(decider.id()) && !hostId.equals(applicant.getId())) {
            notificationService.notifyOne(hostId, type,
                    approved ? "✅ 내 벙 참여를 승인했어요" : "❎ 내 벙 참여 신청을 거절했어요",
                    who + " · " + decider.name() + "님이 처리", link(meetup));
        }
    }

    private static List<Long> confirmedMemberIds(Meetup m) {
        return m.getParticipants().stream()
                .filter(p -> p.isConfirmed() && !p.isGuest())
                .map(p -> p.getMember().getId())
                .toList();
    }

    private static String label(Meetup m) {
        return "[" + m.getCategory().getLabel() + "] " + m.getTitle();
    }

    /** 시작 시각이 지금보다 앞이면 거절 */
    private static void checkNotPast(LocalDate date, java.time.LocalTime start, String message) {
        java.time.LocalDateTime now = Times.now();
        if (java.time.LocalDateTime.of(date, start).isBefore(now)) {
            throw ApiException.badRequest(message + " 시작 시간을 지금(" + Times.hhmm(now) + ") 이후로 골라 주세요.");
        }
    }

    private static String whenText(Meetup m) {
        return m.getMeetupDate().getMonthValue() + "/" + m.getMeetupDate().getDayOfMonth() + " "
                + m.getStartTime().toString().substring(0, 5);
    }

    private static String link(Meetup m) {
        return "/meetups/" + m.getId();
    }

    MeetupResponse toResponse(Meetup m, Long viewerId, LocalDate today) {
        Member host = m.getHost();
        PersonDto hostDto = host == null
                ? new PersonDto(null, "(탈퇴 회원)", 0, null, false, null)
                : new PersonDto(host.getId(), host.displayName(), host.getBirthYear().intValue(), host.getGender(), false, null);
        List<ParticipantDto> confirmed = m.getParticipants().stream()
                .filter(MeetupParticipant::isConfirmed).map(p -> toParticipant(p, m)).toList();
        List<ParticipantDto> pending = m.getParticipants().stream()
                .filter(p -> !p.isConfirmed()).map(p -> toParticipant(p, m)).toList();
        String myStatus = m.findSelf(viewerId).map(p -> p.getStatus().name()).orElse("NONE");
        return new MeetupResponse(m.getId(), m.getCategory(), m.getCategory().getLabel(), m.getTitle(),
                m.getGmName(), m.getMeetupDate(), m.getStartTime(), m.getEndTime(), m.getRoom(),
                m.getCapacity(), m.participantCount(), m.remaining(), m.getStatus(), m.isRecruiting(Times.now()),
                m.getDescription(), hostDto, m.isHost(viewerId), m.isConfirmedMember(viewerId), myStatus,
                confirmed, pending.size(), pending, m.getCreatedAt());
    }

    private static ParticipantDto toParticipant(MeetupParticipant p, Meetup m) {
        Member member = p.getMember();
        if (p.isGuest()) {
            return new ParticipantDto(p.getId(), null, p.getGuestName(),
                    p.getGuestBirthYear() == null ? null : p.getGuestBirthYear().intValue(), p.getGuestGender(),
                    true, member.displayName(), member.getId(), false);
        }
        return new ParticipantDto(p.getId(), member.getId(), member.displayName(), member.getBirthYear().intValue(),
                member.getGender(), false, null, null, m.isHost(member.getId()));
    }

    private MeetupParticipant findParticipant(Meetup meetup, Long participantId) {
        return meetup.findParticipant(participantId)
                .orElseThrow(() -> ApiException.notFound("신청 정보를 찾을 수 없습니다."));
    }

    private void checkHostOrManager(Meetup meetup, AuthMember me) {
        if (!meetup.isHost(me.id()) && !me.isManager()) {
            throw ApiException.forbidden("주최자만 할 수 있습니다.");
        }
    }

    private Meetup find(Long id) {
        return meetupRepository.findById(id).orElseThrow(() -> ApiException.notFound("일정을 찾을 수 없습니다."));
    }

    private Meetup findForUpdate(Long id) {
        return meetupRepository.findByIdForUpdate(id).orElseThrow(() -> ApiException.notFound("일정을 찾을 수 없습니다."));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
