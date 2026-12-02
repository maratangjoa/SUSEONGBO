package com.ssb.scheduler.service;

import java.text.Collator;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.meetup.Meetup;
import com.ssb.scheduler.domain.meetup.MeetupParticipant;
import com.ssb.scheduler.domain.meetup.MeetupParticipantRepository;
import com.ssb.scheduler.domain.meetup.MeetupRepository;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.official.OfficialParticipation;
import com.ssb.scheduler.domain.official.OfficialParticipationRepository;
import com.ssb.scheduler.domain.official.OfficialSchedule;
import com.ssb.scheduler.domain.official.OfficialScheduleRepository;
import com.ssb.scheduler.web.dto.ScheduleDtos.CalendarDay;
import com.ssb.scheduler.web.dto.ScheduleDtos.CalendarMonthResponse;
import com.ssb.scheduler.web.dto.ScheduleDtos.DayDetailResponse;
import com.ssb.scheduler.web.dto.ScheduleDtos.MeetupResponse;
import com.ssb.scheduler.web.dto.ScheduleDtos.TimelineBar;
import com.ssb.scheduler.web.dto.ScheduleDtos.TimelineResponse;
import com.ssb.scheduler.web.dto.ScheduleDtos.TimelineRow;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CalendarService {

    private static final Collator KOREAN = Collator.getInstance(Locale.KOREAN);

    private final OfficialScheduleRepository officialScheduleRepository;
    private final OfficialParticipationRepository officialParticipationRepository;
    private final MeetupRepository meetupRepository;
    private final MeetupParticipantRepository meetupParticipantRepository;
    private final OfficialService officialService;
    private final MeetupService meetupService;

    /** 월간 캘린더: 날짜별 공식 일정 인원(N명) / 개별 일정 수(N건) / 내 참여 여부 */
    public CalendarMonthResponse month(int year, int month, Long viewerId) {
        if (month < 1 || month > 12) {
            throw ApiException.badRequest("월을 확인해 주세요.");
        }
        YearMonth ym = YearMonth.of(year, month);
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.atEndOfMonth();

        Set<LocalDate> officialDates = new HashSet<>();
        officialScheduleRepository.findByScheduleDateBetweenOrderByScheduleDateAsc(from, to)
                .forEach(s -> officialDates.add(s.getScheduleDate()));

        Map<LocalDate, Integer> officialCount = new HashMap<>();
        Set<LocalDate> joined = new HashSet<>();
        for (OfficialParticipation p : officialParticipationRepository.findAllInRange(from, to)) {
            LocalDate d = p.getOfficialSchedule().getScheduleDate();
            officialCount.merge(d, 1, Integer::sum);
            if (!p.isGuest() && p.getMember().getId().equals(viewerId)) {
                joined.add(d);
            }
        }

        Map<LocalDate, Integer> meetupCount = new HashMap<>();
        for (Meetup m : meetupRepository.findActiveInRange(from, to)) {
            meetupCount.merge(m.getMeetupDate(), 1, Integer::sum);
        }
        for (MeetupParticipant p : meetupParticipantRepository.findSelfInRange(viewerId, from, to)) {
            if (p.isConfirmed()) {
                joined.add(p.getMeetup().getMeetupDate());
            }
        }

        List<CalendarDay> days = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            days.add(new CalendarDay(d, officialDates.contains(d), officialCount.getOrDefault(d, 0),
                    meetupCount.getOrDefault(d, 0), joined.contains(d)));
        }
        return new CalendarMonthResponse(year, month, days);
    }

    /** 날짜 상세: 공식 일정 + 그날의 개별 일정 */
    public DayDetailResponse day(LocalDate date, Long viewerId) {
        LocalDate today = Times.today();
        List<MeetupResponse> meetups = meetupRepository.findActiveInRange(date, date).stream()
                .sorted(Comparator.comparing(Meetup::getStartTime))
                .map(m -> meetupService.toResponse(m, viewerId, today))
                .toList();
        return new DayDetailResponse(date, officialService.findByDate(date, viewerId).orElse(null), meetups);
    }

    /**
     * 참여 현황(막대그래프) 데이터.
     * 사람별로 한 줄, 공식/개별 막대를 모두 담는다. 화면 탭에서 kind 로 걸러서 그린다.
     * 정렬: 회원 가나다순, 게스트는 초대한 회원 바로 아래.
     */
    public TimelineResponse timeline(LocalDate date) {
        Map<String, RowBuilder> rows = new LinkedHashMap<>();

        for (OfficialParticipation p : officialParticipationRepository.findAllInRange(date, date)) {
            OfficialSchedule s = p.getOfficialSchedule();
            row(rows, p.getMember(), p.getGuestName(), p.getGuestBirthYear(), p.getGuestGender())
                    .bars.add(new TimelineBar("OFFICIAL", s.getTitle(), p.getStartTime(), p.getEndTime()));
        }
        for (MeetupParticipant p : meetupParticipantRepository.findAllInRange(date, date)) {
            Meetup m = p.getMeetup();
            String title = m.getCategory().getLabel() + " - " + m.getTitle();
            row(rows, p.getMember(), p.getGuestName(), p.getGuestBirthYear(), p.getGuestGender())
                    .bars.add(new TimelineBar("MEETUP", title, m.getStartTime(), m.getEndTime()));
        }

        List<RowBuilder> sorted = new ArrayList<>(rows.values());
        sorted.sort(Comparator
                .comparing((RowBuilder r) -> r.ownerName, KOREAN)   // 초대 회원(본인) 기준 그룹
                .thenComparing(r -> r.guest)                        // 회원 본인 먼저
                .thenComparing(r -> r.name, KOREAN));

        int startHour = 12;
        int endHour = 24;
        for (RowBuilder r : sorted) {
            for (TimelineBar b : r.bars) {
                startHour = Math.min(startHour, b.start().getHour());
                endHour = Math.max(endHour, ceilHour(b.end()));
            }
        }
        List<TimelineRow> result = sorted.stream()
                .map(r -> new TimelineRow(r.name, r.birthYear, r.gender, r.guest, r.guest ? r.ownerName : null,
                        r.bars.stream().sorted(Comparator.comparing(TimelineBar::start)).toList()))
                .toList();
        return new TimelineResponse(date, startHour, Math.min(endHour, 24), result);
    }

    private static int ceilHour(LocalTime t) {
        return t.getMinute() > 0 || t.getSecond() > 0 ? t.getHour() + 1 : t.getHour();
    }

    private static RowBuilder row(Map<String, RowBuilder> rows, Member member, String guestName,
                                  Short guestBirthYear, String guestGender) {
        boolean guest = guestName != null;
        String key = guest ? "G" + member.getId() + ":" + guestName : "M" + member.getId();
        return rows.computeIfAbsent(key, k -> guest
                ? new RowBuilder(guestName, guestBirthYear == null ? null : guestBirthYear.intValue(),
                        guestGender, true, member.displayName())
                : new RowBuilder(member.displayName(), member.getBirthYear().intValue(), member.getGender(), false,
                        member.displayName()));
    }

    private static final class RowBuilder {
        final String name;
        final Integer birthYear;
        final String gender;
        final boolean guest;
        final String ownerName;
        final List<TimelineBar> bars = new ArrayList<>();

        RowBuilder(String name, Integer birthYear, String gender, boolean guest, String ownerName) {
            this.name = name;
            this.birthYear = birthYear;
            this.gender = gender;
            this.guest = guest;
            this.ownerName = ownerName;
        }
    }
}
