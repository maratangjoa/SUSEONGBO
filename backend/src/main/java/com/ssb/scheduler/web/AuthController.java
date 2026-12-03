package com.ssb.scheduler.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.ssb.scheduler.service.AuthService;
import com.ssb.scheduler.web.dto.AuthDtos.AvailableResponse;
import com.ssb.scheduler.web.dto.AuthDtos.FindIdRequest;
import com.ssb.scheduler.web.dto.AuthDtos.FindIdResponse;
import com.ssb.scheduler.web.dto.AuthDtos.LoginRequest;
import com.ssb.scheduler.web.dto.AuthDtos.MessageResponse;
import com.ssb.scheduler.web.dto.AuthDtos.RefreshRequest;
import com.ssb.scheduler.web.dto.AuthDtos.ResetConfirmRequest;
import com.ssb.scheduler.web.dto.AuthDtos.ResetRequest;
import com.ssb.scheduler.web.dto.AuthDtos.SignupRequest;
import com.ssb.scheduler.web.dto.AuthDtos.TokenResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse signup(@Valid @RequestBody SignupRequest req, HttpServletRequest http) {
        authService.signup(req, http.getRemoteAddr());
        return new MessageResponse("가입 신청이 완료되었습니다. 방장 승인 후 로그인할 수 있어요.");
    }

    @GetMapping("/check-id")
    public AvailableResponse checkId(@RequestParam String loginId) {
        return new AvailableResponse(authService.isLoginIdAvailable(loginId));
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        return authService.login(req, http.getRemoteAddr());
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest req) {
        return authService.refresh(req.refreshToken());
    }

    @PostMapping("/logout")
    public MessageResponse logout(@RequestBody(required = false) RefreshRequest req) {
        authService.logout(req == null ? null : req.refreshToken());
        return new MessageResponse("로그아웃되었습니다.");
    }

    @PostMapping("/find-id")
    public FindIdResponse findId(@Valid @RequestBody FindIdRequest req, HttpServletRequest http) {
        return authService.findId(req, http.getRemoteAddr());
    }

    @PostMapping("/password-reset/request")
    public MessageResponse requestReset(@Valid @RequestBody ResetRequest req, HttpServletRequest http) {
        authService.requestPasswordReset(req, http.getRemoteAddr());
        return new MessageResponse("가입한 이메일로 인증코드를 보냈습니다. (10분 유효)");
    }

    @PostMapping("/password-reset/confirm")
    public MessageResponse confirmReset(@Valid @RequestBody ResetConfirmRequest req, HttpServletRequest http) {
        authService.confirmPasswordReset(req, http.getRemoteAddr());
        return new MessageResponse("비밀번호가 변경되었습니다. 새 비밀번호로 로그인해 주세요.");
    }
}
