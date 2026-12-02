package com.ssb.scheduler.web;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.service.CalendarService;
import com.ssb.scheduler.web.dto.ScheduleDtos.CalendarMonthResponse;
import com.ssb.scheduler.web.dto.ScheduleDtos.DayDetailResponse;
import com.ssb.scheduler.web.dto.ScheduleDtos.TimelineResponse;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/calendar")
@RequiredArgsConstructor
public class CalendarController {

    private final CalendarService calendarService;

    @GetMapping
    public CalendarMonthResponse month(@RequestParam int year, @RequestParam int month,
                                       @AuthenticationPrincipal AuthMember me) {
        return calendarService.month(year, month, me.id());
    }

    @GetMapping("/{date}")
    public DayDetailResponse day(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                 @AuthenticationPrincipal AuthMember me) {
        return calendarService.day(date, me.id());
    }

    @GetMapping("/{date}/timeline")
    public TimelineResponse timeline(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return calendarService.timeline(date);
    }
}
