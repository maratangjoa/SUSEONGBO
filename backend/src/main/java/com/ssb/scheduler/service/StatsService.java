package com.ssb.scheduler.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.meetup.MeetupParticipantRepository;
import com.ssb.scheduler.domain.official.OfficialParticipationRepository;
import com.ssb.scheduler.web.dto.MemberDtos.MonthCount;
import com.ssb.scheduler.web.dto.MemberDtos.StatsResponse;

import lombok.RequiredArgsConstructor;

/**
 * 참여 통계.
 * 참여 1회 = 회원 본인이 확정 참여한 일정 1건 (공식 + 개별 합산, 오늘까지)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatsService {

    private static final LocalDate BEGINNING = LocalDate.of(2000, 1, 1);

    private final OfficialParticipationRepository officialRepo;
    private final MeetupParticipantRepository meetupRepo;

    public StatsResponse statsOf(Long memberId) {
        LocalDate today = Times.today();
        List<LocalDate> dates = Stream.concat(
                officialRepo.findSelfInRange(memberId, BEGINNING, today).stream()
                        .map(p -> p.getOfficialSchedule().getScheduleDate()),
                meetupRepo.findSelfInRange(memberId, BEGINNING, today).stream()
                        .filter(p -> p.isConfirmed())            // 확정된 참여만
                        .map(p -> p.getMeetup().getMeetupDate()))
                .toList();

        LocalDate last = dates.stream().max(LocalDate::compareTo).orElse(null);

        YearMonth thisMonth = YearMonth.from(today);
        List<MonthCount> recent = new ArrayList<>();
        for (int i = 2; i >= 0; i--) {           // 2달 전, 지난달, 이번 달
            YearMonth ym = thisMonth.minusMonths(i);
            long count = dates.stream().filter(d -> YearMonth.from(d).equals(ym)).count();
            recent.add(new MonthCount(ym.toString(), count));
        }
        long thisMonthCount = recent.get(recent.size() - 1).count();
        return new StatsResponse(last, thisMonthCount, recent);
    }

    /** 회원별 마지막 참여일 */
    public Map<Long, LocalDate> lastDates() {
        LocalDate today = Times.today();
        Map<Long, LocalDate> result = new HashMap<>();
        Stream.concat(officialRepo.lastDatePerMember(today).stream(), meetupRepo.lastDatePerMember(today).stream())
                .forEach(row -> result.merge((Long) row[0], (LocalDate) row[1],
                        (a, b) -> a.isAfter(b) ? a : b));
        return result;
    }

    /** 회원별 이번 달 참여 횟수 */
    public Map<Long, Long> thisMonthCounts() {
        LocalDate today = Times.today();
        LocalDate first = today.withDayOfMonth(1);
        Map<Long, Long> result = new HashMap<>();
        Stream.concat(officialRepo.countPerMember(first, today).stream(), meetupRepo.countPerMember(first, today).stream())
                .forEach(row -> result.merge((Long) row[0], (Long) row[1], Long::sum));
        return result;
    }
}
