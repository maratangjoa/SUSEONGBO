package com.ssb.scheduler.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.meetup.Meetup;
import com.ssb.scheduler.domain.meetup.MeetupParticipantRepository;
import com.ssb.scheduler.domain.official.OfficialParticipationRepository;
import com.ssb.scheduler.domain.official.OfficialSchedule;
import com.ssb.scheduler.web.dto.ScheduleDtos.DashboardResponse;
import com.ssb.scheduler.web.dto.ScheduleDtos.MyScheduleItem;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MyScheduleService {

    private static final int PAST_DAYS = 90;

    private final OfficialParticipationRepository officialParticipationRepository;
    private final MeetupParticipantRepository meetupParticipantRepository;
    private final MeetupService meetupService;
    private final StatsService statsService;

    /** 나의 일정 (최근 90일 ~ 1년 뒤). 화면에서 오늘 기준으로 예정/지난 일정으로 나눔 */
    public List<MyScheduleItem> mySchedules(Long memberId) {
        LocalDate today = Times.today();
        LocalDate from = today.minusDays(PAST_DAYS);
        LocalDate to = today.plusYears(1);
        List<MyScheduleItem> items = new ArrayList<>();

        officialParticipationRepository.findSelfInRange(memberId, from, to).forEach(p -> {
            OfficialSchedule s = p.getOfficialSchedule();
            items.add(new MyScheduleItem("OFFICIAL", s.getId(), s.getScheduleDate(), p.getStartTime(),
                    p.getEndTime(), s.getTitle(), s.getLocation(), false, false));
        });
        meetupParticipantRepository.findSelfInRange(memberId, from, to).forEach(p -> {
            Meetup m = p.getMeetup();
            items.add(new MyScheduleItem("MEETUP", m.getId(), m.getMeetupDate(), m.getStartTime(), m.getEndTime(),
                    m.getCategory().getLabel() + " - " + m.getTitle(), m.getLocation(), m.isHost(memberId),
                    !p.isConfirmed()));
        });
        items.sort(Comparator.comparing(MyScheduleItem::date).thenComparing(MyScheduleItem::startTime));
        return items;
    }

    public DashboardResponse dashboard(Long memberId) {
        LocalDate today = Times.today();
        long myUpcoming = mySchedules(memberId).stream()
                .filter(i -> !i.pending() && !i.date().isBefore(today)).count();
        return new DashboardResponse(statsService.statsOf(memberId).lastParticipationDate(),
                meetupService.countRecruiting(), meetupService.countClosed(), myUpcoming);
    }
}
