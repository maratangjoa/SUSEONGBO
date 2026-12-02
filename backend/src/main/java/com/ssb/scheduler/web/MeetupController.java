package com.ssb.scheduler.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.service.MeetupService;
import com.ssb.scheduler.web.dto.ScheduleDtos.GuestDto;
import com.ssb.scheduler.web.dto.ScheduleDtos.MeetupRequest;
import com.ssb.scheduler.web.dto.ScheduleDtos.MeetupResponse;
import com.ssb.scheduler.web.dto.ScheduleDtos.MeetupStatusRequest;
import com.ssb.scheduler.web.dto.ScheduleDtos.RoomRequest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/meetups")
@RequiredArgsConstructor
public class MeetupController {

    private final MeetupService meetupService;

    @GetMapping
    public List<MeetupResponse> list(@RequestParam(defaultValue = "open") String tab,
                                     @RequestParam(defaultValue = "date") String sort,
                                     @AuthenticationPrincipal AuthMember me) {
        return meetupService.list(tab, sort, me.id());
    }

    @GetMapping("/{id}")
    public MeetupResponse get(@PathVariable Long id, @AuthenticationPrincipal AuthMember me) {
        return meetupService.get(id, me.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MeetupResponse create(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody MeetupRequest req) {
        return meetupService.create(me.id(), req);
    }

    @PutMapping("/{id}")
    public MeetupResponse update(@PathVariable Long id, @AuthenticationPrincipal AuthMember me,
                                 @Valid @RequestBody MeetupRequest req) {
        return meetupService.update(id, me, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal AuthMember me) {
        meetupService.delete(id, me);
    }

    @PatchMapping("/{id}/status")
    public MeetupResponse status(@PathVariable Long id, @AuthenticationPrincipal AuthMember me,
                                 @Valid @RequestBody MeetupStatusRequest req) {
        return meetupService.changeStatus(id, me, req.status());
    }

    /** 방 번호만 수정 (나중에 방이 정해졌을 때) */
    @PatchMapping("/{id}/room")
    public MeetupResponse room(@PathVariable Long id, @AuthenticationPrincipal AuthMember me,
                               @Valid @RequestBody RoomRequest req) {
        return meetupService.changeRoom(id, me, req.room());
    }

    /** 참여 신청 (승인 대기로 등록) */
    @PostMapping("/{id}/join")
    public MeetupResponse join(@PathVariable Long id, @AuthenticationPrincipal AuthMember me) {
        return meetupService.join(id, me.id());
    }

    /** 확정 참여자가 본인 게스트 추가 */
    @PostMapping("/{id}/guests")
    public MeetupResponse addGuest(@PathVariable Long id, @AuthenticationPrincipal AuthMember me,
                                   @Valid @RequestBody GuestDto guest) {
        return meetupService.addGuest(id, me.id(), guest);
    }

    /** 참여 신청 승인 (주최자·방장·운영진) */
    @PatchMapping("/{id}/participants/{participantId}/approve")
    public MeetupResponse approve(@PathVariable Long id, @PathVariable Long participantId,
                                  @AuthenticationPrincipal AuthMember me) {
        return meetupService.approve(id, participantId, me);
    }

    /** 참여 신청 거절 */
    @PatchMapping("/{id}/participants/{participantId}/reject")
    public MeetupResponse reject(@PathVariable Long id, @PathVariable Long participantId,
                                 @AuthenticationPrincipal AuthMember me) {
        return meetupService.reject(id, participantId, me);
    }

    @DeleteMapping("/{id}/join")
    public MeetupResponse leave(@PathVariable Long id, @AuthenticationPrincipal AuthMember me) {
        return meetupService.leave(id, me.id());
    }
}
