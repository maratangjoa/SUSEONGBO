package com.ssb.scheduler.web;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.service.MemberService;
import com.ssb.scheduler.web.dto.AuthDtos.MessageResponse;
import com.ssb.scheduler.web.dto.MemberDtos.MemberListItem;
import com.ssb.scheduler.web.dto.MemberDtos.NameChangeRequest;
import com.ssb.scheduler.web.dto.MemberDtos.ProfileView;
import com.ssb.scheduler.web.dto.MemberDtos.RoleChangeRequest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @GetMapping
    public List<MemberListItem> list(@AuthenticationPrincipal AuthMember me) {
        return memberService.list(me);
    }

    @GetMapping("/pending")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public List<MemberListItem> pending(@AuthenticationPrincipal AuthMember me) {
        return memberService.pending(me);
    }

    /** 회원 프로필 보기 (공개 설정 반영) */
    @GetMapping("/{id}/profile")
    public ProfileView profile(@AuthenticationPrincipal AuthMember me, @PathVariable Long id) {
        return memberService.profile(me, id);
    }

    /** (방장) 회원 이름 변경 */
    @PatchMapping("/{id}/name")
    @PreAuthorize("hasRole('OWNER')")
    public MessageResponse changeName(@PathVariable Long id, @Valid @RequestBody NameChangeRequest req) {
        memberService.changeName(id, req.name());
        return new MessageResponse("이름을 변경했습니다.");
    }

    @PatchMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public MessageResponse approve(@PathVariable Long id) {
        memberService.approve(id);
        return new MessageResponse("가입을 승인했습니다.");
    }

    @PatchMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public MessageResponse reject(@AuthenticationPrincipal AuthMember me, @PathVariable Long id) {
        memberService.reject(me, id);
        return new MessageResponse("가입을 거절했습니다.");
    }

    @PatchMapping("/{id}/ban")
    @PreAuthorize("hasRole('OWNER')")
    public MessageResponse ban(@AuthenticationPrincipal AuthMember me, @PathVariable Long id) {
        memberService.ban(me, id);
        return new MessageResponse("추방했습니다.");
    }

    @PatchMapping("/{id}/role")
    @PreAuthorize("hasRole('OWNER')")
    public MessageResponse role(@AuthenticationPrincipal AuthMember me, @PathVariable Long id,
                                @Valid @RequestBody RoleChangeRequest req) {
        memberService.changeRole(me, id, req.role());
        return new MessageResponse("권한을 변경했습니다.");
    }
}
