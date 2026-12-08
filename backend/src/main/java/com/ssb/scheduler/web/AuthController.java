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
import com.ssb.scheduler.web.dto.AuthDtos.LoginRequest;
import com.ssb.scheduler.web.dto.AuthDtos.MessageResponse;
import com.ssb.scheduler.web.dto.AuthDtos.ResetConfirmRequest;
import com.ssb.scheduler.web.dto.AuthDtos.ResetRequest;
import com.ssb.scheduler.web.dto.AuthDtos.SignupRequest;
import com.ssb.scheduler.web.dto.AuthDtos.TokenResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final com.ssb.scheduler.service.DormancyService dormancyService;
    private final AuthCookies cookies;

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse signup(@Valid @RequestBody SignupRequest req, HttpServletRequest http) {
        authService.signup(req, http.getRemoteAddr());
        return new MessageResponse("가입 신청이 완료되었습니다. 방장 승인 후 로그인할 수 있어요.");
    }

    /** 휴면 해제 요청 (로그인이 막혀 있으므로 이메일·비밀번호로 본인 확인) */
    @PostMapping("/dormant-release")
    public MessageResponse dormantRelease(@Valid @RequestBody com.ssb.scheduler.web.dto.AttendanceDtos.ReleaseRequest req,
                                          HttpServletRequest http) {
        return new MessageResponse(dormancyService.requestRelease(req.email(), req.password(), http.getRemoteAddr()));
    }

    @GetMapping("/check-email")
    public AvailableResponse checkEmail(@RequestParam String email, HttpServletRequest http) {
        return authService.checkEmail(email, http.getRemoteAddr());
    }

    /** 로그인: 접근 토큰은 응답 본문, 갱신 토큰은 HttpOnly 쿠키로 */
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest req, HttpServletRequest http, HttpServletResponse res) {
        TokenResponse t = authService.login(req, http.getRemoteAddr());
        cookies.write(res, t.refreshToken(), t.refreshExpiresAt(), req.keepLogin());
        return withoutRefresh(t);
    }

    /** 쿠키의 갱신 토큰으로 새 접근 토큰 발급 (앱을 새로 열 때·30분마다) */
    @PostMapping("/refresh")
    public TokenResponse refresh(HttpServletRequest http, HttpServletResponse res) {
        cookies.requireCsrfHeader(http);
        AuthCookies.Found found = cookies.read(http);
        if (found == null) {
            throw com.ssb.scheduler.common.ApiException.unauthorized("INVALID_REFRESH", "다시 로그인해 주세요.");
        }
        try {
            TokenResponse t = authService.refresh(found.token());
            cookies.write(res, t.refreshToken(), t.refreshExpiresAt(), found.keep());
            return withoutRefresh(t);
        } catch (com.ssb.scheduler.common.ApiException e) {
            cookies.clear(res);
            throw e;
        }
    }

    @PostMapping("/logout")
    public MessageResponse logout(HttpServletRequest http, HttpServletResponse res) {
        cookies.requireCsrfHeader(http);
        AuthCookies.Found found = cookies.read(http);
        authService.logout(found == null ? null : found.token());
        cookies.clear(res);
        return new MessageResponse("로그아웃되었습니다.");
    }

    private static TokenResponse withoutRefresh(TokenResponse t) {
        return new TokenResponse(t.accessToken(), null, t.refreshExpiresAt(), t.member());
    }

    @PostMapping("/password-reset/request")
    public MessageResponse requestReset(@Valid @RequestBody ResetRequest req, HttpServletRequest http) {
        authService.requestPasswordReset(req, http.getRemoteAddr());
        return new MessageResponse("입력한 아이디·이메일이 맞으면 가입한 이메일로 인증코드를 보냈어요. (10분 유효)");
    }

    @PostMapping("/password-reset/confirm")
    public MessageResponse confirmReset(@Valid @RequestBody ResetConfirmRequest req, HttpServletRequest http) {
        authService.confirmPasswordReset(req, http.getRemoteAddr());
        return new MessageResponse("비밀번호가 변경되었습니다. 새 비밀번호로 로그인해 주세요.");
    }
}
