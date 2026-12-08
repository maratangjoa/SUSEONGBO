package com.ssb.scheduler.service;

import java.text.Collator;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.meetup.MeetupRepository;
import com.ssb.scheduler.domain.former.FormerMemberRepository;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.member.MemberStatus;
import com.ssb.scheduler.domain.member.Role;
import com.ssb.scheduler.domain.notification.NotificationType;
import com.ssb.scheduler.domain.official.OfficialParticipation;
import com.ssb.scheduler.domain.official.OfficialParticipationRepository;
import com.ssb.scheduler.domain.official.OfficialScheduleRepository;
import com.ssb.scheduler.web.dto.AdminDtos.AdminMemberItem;
import com.ssb.scheduler.web.dto.AdminDtos.FormerItem;
import com.ssb.scheduler.web.dto.AdminDtos.InactiveMember;
import com.ssb.scheduler.web.dto.AdminDtos.OfficialItem;
import com.ssb.scheduler.web.dto.AdminDtos.Summary;
import com.ssb.scheduler.web.dto.AdminDtos.TopMember;
import com.ssb.scheduler.web.dto.ScheduleDtos.MeetupResponse;

import lombok.RequiredArgsConstructor;

/** 방장·부방장 전용 관리 기능 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminService {

    /** 이 기간 이상 참여가 없으면 '장기 미참여'로 표시 */
    private static final int INACTIVE_DAYS = 30;
    private static final Collator KOREAN = Collator.getInstance(Locale.KOREAN);

    private final MemberRepository memberRepository;
    private final OfficialScheduleRepository officialScheduleRepository;
    private final OfficialParticipationRepository officialParticipationRepository;
    private final MeetupRepository meetupRepository;
    private final MeetupService meetupService;
    private final StatsService statsService;
    private final NotificationService notificationService;
    private final FormerMemberRepository formerMemberRepository;

    public Summary summary() {
        LocalDate today = Times.today();
        Map<Long, LocalDate> lastDates = statsService.lastDates();
        Map<Long, Long> monthCounts = statsService.thisMonthCounts();
        List<Member> active = memberRepository.findByStatusOrderByNameAsc(MemberStatus.ACTIVE);

        List<InactiveMember> inactive = active.stream()
                .map(m -> {
                    LocalDate last = lastDates.get(m.getId());
                    long days = last == null ? -1 : ChronoUnit.DAYS.between(last, today);
                    return new InactiveMember(m.getId(), m.getName(), m.getBirthYear(), m.getGender(), last, days,
                            m.getCreatedAt());
                })
                .filter(i -> i.daysSince() < 0 || i.daysSince() >= INACTIVE_DAYS)
                .sorted(Comparator.comparingLong((InactiveMember i) -> i.daysSince() < 0 ? Long.MAX_VALUE : i.daysSince())
                        .reversed())
                .toList();

        List<TopMember> top = active.stream()
                .filter(m -> monthCounts.getOrDefault(m.getId(), 0L) > 0)
                .map(m -> new TopMember(m.getId(), m.getName(), m.getBirthYear(), m.getGender(),
                        monthCounts.get(m.getId())))
                .sorted(Comparator.comparingLong(TopMember::count).reversed())
                .limit(5)
                .toList();

        long managers = active.stream().filter(m -> m.getRole() != Role.MEMBER).count();
        // 앞으로 30일 중 공식일정 참여자가 있는 날 수
        long upcoming = officialParticipationRepository.findAllInRange(today, today.plusDays(30)).stream()
                .map(p -> p.getOfficialSchedule().getScheduleDate()).distinct().count();
        long monthTotal = monthCounts.values().stream().mapToLong(Long::longValue).sum();

        return new Summary(active.size(), memberRepository.countByStatus(MemberStatus.PENDING), managers, monthTotal,
                upcoming, meetupService.countRecruiting(), inactive, top);
    }

    public List<AdminMemberItem> members(MemberStatus status) {
        Map<Long, LocalDate> lastDates = statsService.lastDates();
        Map<Long, Long> monthCounts = statsService.thisMonthCounts();
        return memberRepository.findByStatusOrderByNameAsc(status).stream()
                .sorted(Comparator.comparing(Member::getName, KOREAN))
                .map(m -> {
                    boolean exempt = m.isDormancyExempt() || m.getStatus() != MemberStatus.ACTIVE;
                    LocalDate deadline = exempt ? null : m.dormancyDeadline(DormancyService.LIMIT_DAYS);
                    Long left = deadline == null ? null : ChronoUnit.DAYS.between(Times.today(), deadline);
                    return new AdminMemberItem(m.getId(), m.displayName(), m.getBirthYear(),
                            m.getGender(), m.getEmail(), m.getRole(), m.getStatus(), lastDates.get(m.getId()),
                            monthCounts.getOrDefault(m.getId(), 0L), m.getLastLoginAt(), m.getCreatedAt(),
                            m.getLastAttendedOn(), deadline, left, m.isDormancyExempt());
                })
                .toList();
    }

    /** 이전 회원 목록 (최근 순) */
    public List<FormerItem> formerMembers() {
        return formerMemberRepository.findAllByOrderByRemovedAtDesc().stream()
                .map(f -> new FormerItem(f.getId(), f.getName(), f.getEmail(), f.getGender(), f.getBirthYear(),
                        f.getStatus().name(), f.getStatus().getLabel(), f.getRemovedAt(),
                        f.getStatus().isPermanent() ? null : f.getRemovedAt().plusDays(EmailPolicy.REJOIN_DAYS)))
                .toList();
    }

    /**
     * (방장·부방장) 재가입 허용: 이전 회원 기록을 지워서 같은 이메일로 다시 가입할 수 있게 한다.
     * 피치 못할 사정으로 문의가 온 경우에만 사용.
     */
    @Transactional
    public void allowRejoin(Long formerId) {
        if (!formerMemberRepository.existsById(formerId)) {
            throw ApiException.notFound("이전 회원 기록을 찾을 수 없습니다.");
        }
        formerMemberRepository.deleteById(formerId);
    }

    public List<OfficialItem> officials(int year, int month) {
        YearMonth ym = YearMonth.of(year, month);
        Map<Long, List<OfficialParticipation>> byId = officialParticipationRepository
                .findAllInRange(ym.atDay(1), ym.atEndOfMonth()).stream()
                .collect(java.util.stream.Collectors.groupingBy(p -> p.getOfficialSchedule().getId()));
        return officialScheduleRepository
                .findByScheduleDateBetweenOrderByScheduleDateAsc(ym.atDay(1), ym.atEndOfMonth()).stream()
                .filter(s -> byId.containsKey(s.getId()))      // 참여자가 있는 날만
                .map(s -> {
                    List<OfficialParticipation> ps = byId.get(s.getId());
                    long guests = ps.stream().filter(OfficialParticipation::isGuest).count();
                    String first = ps.stream().map(p -> p.getStartTime().toString()).min(String::compareTo).orElse(null);
                    String last = ps.stream().map(p -> p.getEndTime().toString()).max(String::compareTo).orElse(null);
                    return new OfficialItem(s.getId(), s.getScheduleDate(), s.getRoom(), ps.size() - guests, guests,
                            first, last);
                })
                .toList();
    }

    /** 지난 30일 ~ 앞으로 90일의 모든 벙 (취소 제외) */
    public List<MeetupResponse> meetups(Long viewerId) {
        LocalDate today = Times.today();
        return meetupRepository.findActiveInRange(today.minusDays(30), today.plusDays(90)).stream()
                .sorted(Comparator.comparing((com.ssb.scheduler.domain.meetup.Meetup m) -> m.getMeetupDate()).reversed())
                .map(m -> meetupService.toResponse(m, viewerId, today))
                .toList();
    }

    /** 전체 회원에게 공지 알림 발송 */
    @Transactional
    public void broadcast(Long senderId, String title, String body, String link) {
        notificationService.notifyAllActive(null, NotificationType.BROADCAST, "📣 " + title, body,
                link == null || link.isBlank() ? "/notifications" : link);
    }
}
