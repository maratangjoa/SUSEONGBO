package com.ssb.scheduler.web;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssb.scheduler.domain.member.MemberStatus;
import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.service.AdminService;
import com.ssb.scheduler.web.dto.AdminDtos.AdminMemberItem;
import com.ssb.scheduler.web.dto.AdminDtos.OfficialItem;
import com.ssb.scheduler.web.dto.AdminDtos.Summary;
import com.ssb.scheduler.web.dto.AuthDtos.MessageResponse;
import com.ssb.scheduler.web.dto.NotificationDtos.BroadcastRequest;
import com.ssb.scheduler.web.dto.ScheduleDtos.MeetupResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 관리자 페이지 API — 방장(OWNER)·부방장(MANAGER) 전용 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasAnyRole('OWNER','MANAGER')")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/summary")
    public Summary summary() {
        return adminService.summary();
    }

    @GetMapping("/members")
    public List<AdminMemberItem> members(@RequestParam(defaultValue = "ACTIVE") MemberStatus status) {
        return adminService.members(status);
    }

    @PatchMapping("/members/{id}/unban")
    @PreAuthorize("hasRole('OWNER')")
    public MessageResponse unban(@PathVariable Long id) {
        adminService.unban(id);
        return new MessageResponse("강퇴를 해제했습니다.");
    }

    @GetMapping("/official-schedules")
    public List<OfficialItem> officials(@RequestParam int year, @RequestParam int month) {
        return adminService.officials(year, month);
    }

    @GetMapping("/meetups")
    public List<MeetupResponse> meetups(@AuthenticationPrincipal AuthMember me) {
        return adminService.meetups(me.id());
    }

    @PostMapping("/broadcast")
    public MessageResponse broadcast(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody BroadcastRequest req) {
        adminService.broadcast(me.id(), req.title().trim(), req.body(), req.link());
        return new MessageResponse("전체 회원에게 알림을 보냈습니다.");
    }
}
