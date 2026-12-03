package com.ssb.scheduler.web;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.service.OfficialService;
import com.ssb.scheduler.web.dto.ScheduleDtos.OfficialScheduleResponse;
import com.ssb.scheduler.web.dto.ScheduleDtos.ParticipationRequest;
import com.ssb.scheduler.web.dto.ScheduleDtos.RoomRequest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 공식일정 (날짜 단위 자유 참여) */
@RestController
@RequestMapping("/api/official/{date}")
@RequiredArgsConstructor
public class OfficialController {

    private final OfficialService officialService;

    @GetMapping
    public OfficialScheduleResponse day(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                        @AuthenticationPrincipal AuthMember me) {
        return officialService.day(date, me.id());
    }

    /** 내 참여 시간(+게스트) 등록·수정 */
    @PutMapping("/participation")
    public OfficialScheduleResponse participate(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                                @AuthenticationPrincipal AuthMember me,
                                                @Valid @RequestBody ParticipationRequest req) {
        return officialService.saveParticipation(date, me.id(), req);
    }

    @DeleteMapping("/participation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                       @AuthenticationPrincipal AuthMember me) {
        officialService.cancelParticipation(date, me.id());
    }

    /** 방 번호 수정 (그날 참여자 또는 방장·부방장) */
    @PatchMapping("/room")
    public OfficialScheduleResponse room(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                         @AuthenticationPrincipal AuthMember me, @Valid @RequestBody RoomRequest req) {
        return officialService.changeRoom(date, me, req.room());
    }
}
