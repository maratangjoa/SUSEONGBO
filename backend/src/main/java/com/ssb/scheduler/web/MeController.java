package com.ssb.scheduler.web;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.service.MemberService;
import com.ssb.scheduler.service.MyScheduleService;
import com.ssb.scheduler.service.StatsService;
import com.ssb.scheduler.web.dto.AuthDtos.MessageResponse;
import com.ssb.scheduler.web.dto.MemberDtos.MemberResponse;
import com.ssb.scheduler.web.dto.MemberDtos.PasswordChangeRequest;
import com.ssb.scheduler.web.dto.MemberDtos.ProfileUpdateRequest;
import com.ssb.scheduler.web.dto.MemberDtos.StatsResponse;
import com.ssb.scheduler.web.dto.MemberDtos.WithdrawRequest;
import com.ssb.scheduler.web.dto.ScheduleDtos.DashboardResponse;
import com.ssb.scheduler.web.dto.ScheduleDtos.MyScheduleItem;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MeController {

    private final MemberService memberService;
    private final AuthCookies cookies;
    private final StatsService statsService;
    private final MyScheduleService myScheduleService;

    @GetMapping("/me")
    public MemberResponse me(@AuthenticationPrincipal AuthMember me) {
        return memberService.me(me.id());
    }

    @PutMapping("/me")
    public MemberResponse update(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody ProfileUpdateRequest req) {
        return memberService.updateProfile(me.id(), req);
    }

    @PutMapping("/me/password")
    public MessageResponse changePassword(@AuthenticationPrincipal AuthMember me,
                                          @Valid @RequestBody PasswordChangeRequest req,
                                          HttpServletRequest http) {
        AuthCookies.Found current = cookies.read(http); // 지금 기기는 로그인 유지
        memberService.changePassword(me.id(), req, current == null ? null : current.token());
        return new MessageResponse("비밀번호가 변경되었습니다.");
    }

    /** 회원 탈퇴 */
    @DeleteMapping("/me")
    public MessageResponse withdraw(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody WithdrawRequest req,
                                    HttpServletResponse res) {
        memberService.withdraw(me.id(), req.password());
        cookies.clear(res);
        return new MessageResponse("탈퇴가 완료되었습니다. 그동안 함께해 주셔서 감사합니다.");
    }

    @GetMapping("/me/stats")
    public StatsResponse stats(@AuthenticationPrincipal AuthMember me) {
        return statsService.statsOf(me.id());
    }

    @GetMapping("/me/schedules")
    public List<MyScheduleItem> schedules(@AuthenticationPrincipal AuthMember me) {
        return myScheduleService.mySchedules(me.id());
    }

    @GetMapping("/dashboard")
    public DashboardResponse dashboard(@AuthenticationPrincipal AuthMember me) {
        return myScheduleService.dashboard(me.id());
    }
}
