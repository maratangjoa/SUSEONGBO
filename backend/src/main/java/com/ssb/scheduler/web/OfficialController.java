package com.ssb.scheduler.web;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.service.OfficialService;
import com.ssb.scheduler.web.dto.ScheduleDtos.OfficialScheduleRequest;
import com.ssb.scheduler.web.dto.ScheduleDtos.OfficialScheduleResponse;
import com.ssb.scheduler.web.dto.ScheduleDtos.ParticipationRequest;
import com.ssb.scheduler.web.dto.ScheduleDtos.RoomRequest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/official-schedules")
@RequiredArgsConstructor
public class OfficialController {

    private final OfficialService officialService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public OfficialScheduleResponse create(@AuthenticationPrincipal AuthMember me,
                                           @Valid @RequestBody OfficialScheduleRequest req) {
        return officialService.create(me.id(), req);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public OfficialScheduleResponse update(@PathVariable Long id, @AuthenticationPrincipal AuthMember me,
                                           @Valid @RequestBody OfficialScheduleRequest req) {
        return officialService.update(id, me.id(), req);
    }

    /** 방 번호만 수정 (방장·부방장) */
    @PatchMapping("/{id}/room")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public OfficialScheduleResponse room(@PathVariable Long id, @AuthenticationPrincipal AuthMember me,
                                         @Valid @RequestBody RoomRequest req) {
        return officialService.changeRoom(id, me.id(), req.room());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public void delete(@PathVariable Long id) {
        officialService.delete(id);
    }

    @PutMapping("/{id}/participation")
    public OfficialScheduleResponse participate(@PathVariable Long id, @AuthenticationPrincipal AuthMember me,
                                                @Valid @RequestBody ParticipationRequest req) {
        return officialService.saveParticipation(id, me.id(), req);
    }

    @DeleteMapping("/{id}/participation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable Long id, @AuthenticationPrincipal AuthMember me) {
        officialService.cancelParticipation(id, me.id());
    }
}
