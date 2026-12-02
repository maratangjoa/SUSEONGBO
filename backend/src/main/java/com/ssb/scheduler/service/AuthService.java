package com.ssb.scheduler.service;

import java.time.OffsetDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.common.BirthYears;
import com.ssb.scheduler.common.Hashes;
import com.ssb.scheduler.domain.auth.PasswordResetCode;
import com.ssb.scheduler.domain.auth.PasswordResetCodeRepository;
import com.ssb.scheduler.domain.auth.RefreshToken;
import com.ssb.scheduler.domain.auth.RefreshTokenRepository;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.security.JwtProvider;
import com.ssb.scheduler.web.dto.AuthDtos.FindIdRequest;
import com.ssb.scheduler.web.dto.AuthDtos.FindIdResponse;
import com.ssb.scheduler.web.dto.AuthDtos.LoginRequest;
import com.ssb.scheduler.web.dto.AuthDtos.ResetConfirmRequest;
import com.ssb.scheduler.web.dto.AuthDtos.ResetRequest;
import com.ssb.scheduler.web.dto.AuthDtos.SignupRequest;
import com.ssb.scheduler.web.dto.AuthDtos.TokenResponse;
import com.ssb.scheduler.web.dto.MemberDtos;
import com.ssb.scheduler.web.dto.MemberDtos.MemberResponse;

@Service
public class AuthService {

    private final MemberRepository memberRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetCodeRepository resetCodeRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final MailService mailService;
    private final long keepDays;
    private final long sessionHours;

    public AuthService(MemberRepository memberRepository, RefreshTokenRepository refreshTokenRepository,
                       PasswordResetCodeRepository resetCodeRepository, PasswordEncoder passwordEncoder,
                       JwtProvider jwtProvider, MailService mailService,
                       @Value("${app.refresh.keep-days}") long keepDays,
                       @Value("${app.refresh.session-hours}") long sessionHours) {
        this.memberRepository = memberRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.resetCodeRepository = resetCodeRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtProvider = jwtProvider;
        this.mailService = mailService;
        this.keepDays = keepDays;
        this.sessionHours = sessionHours;
    }

    @Transactional
    public void signup(SignupRequest req) {
        String loginId = req.loginId().trim();
        String name = req.name().trim();
        String email = req.email().trim().toLowerCase();
        if (memberRepository.existsByLoginId(loginId)) {
            throw ApiException.conflict("이미 사용 중인 아이디입니다.");
        }
        if (memberRepository.existsByName(name)) {
            throw ApiException.conflict("이미 사용 중인 이름입니다. 구분할 수 있게 바꿔 주세요. (예: 유진A)");
        }
        if (memberRepository.existsByEmail(email)) {
            throw ApiException.conflict("이미 가입된 이메일입니다.");
        }
        Member member = new Member(loginId, passwordEncoder.encode(req.password()), name,
                BirthYears.toFullYear(req.birthYear()), req.gender(), email, MemberDtos.joinGames(req.preferredGames()));
        memberRepository.save(member);
    }

    @Transactional(readOnly = true)
    public boolean isLoginIdAvailable(String loginId) {
        return loginId != null && !loginId.isBlank() && !memberRepository.existsByLoginId(loginId.trim());
    }

    @Transactional
    public TokenResponse login(LoginRequest req) {
        Member member = memberRepository.findByLoginId(req.loginId().trim())
                .filter(m -> passwordEncoder.matches(req.password(), m.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("BAD_CREDENTIALS", "아이디 또는 비밀번호가 올바르지 않습니다."));

        switch (member.getStatus()) {
            case PENDING -> throw new ApiException(HttpStatus.FORBIDDEN, "PENDING", "방장 승인 대기 중입니다. 승인 후 이용할 수 있어요.");
            case REJECTED -> throw new ApiException(HttpStatus.FORBIDDEN, "REJECTED", "가입이 거절된 계정입니다.");
            case BANNED -> throw new ApiException(HttpStatus.FORBIDDEN, "BANNED", "이용이 제한된 계정입니다.");
            case WITHDRAWN -> throw new ApiException(HttpStatus.FORBIDDEN, "WITHDRAWN", "탈퇴한 계정입니다.");
            default -> { }
        }
        member.markLogin();
        OffsetDateTime expiresAt = req.keepLogin()
                ? OffsetDateTime.now().plusDays(keepDays)
                : OffsetDateTime.now().plusHours(sessionHours);
        return issueTokens(member, expiresAt);
    }

    /** 갱신 토큰으로 새 토큰 발급 (기존 갱신 토큰은 폐기하고 같은 만료일로 교체) */
    @Transactional
    public TokenResponse refresh(String refreshToken) {
        RefreshToken saved = refreshTokenRepository.findByTokenHash(Hashes.sha256(refreshToken))
                .orElseThrow(() -> ApiException.unauthorized("INVALID_REFRESH", "다시 로그인해 주세요."));
        refreshTokenRepository.delete(saved);
        if (saved.isExpired() || !saved.getMember().isActive()) {
            throw ApiException.unauthorized("INVALID_REFRESH", "다시 로그인해 주세요.");
        }
        return issueTokens(saved.getMember(), saved.getExpiresAt());
    }

    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokenRepository.findByTokenHash(Hashes.sha256(refreshToken))
                    .ifPresent(refreshTokenRepository::delete);
        }
    }

    @Transactional(readOnly = true)
    public FindIdResponse findId(FindIdRequest req) {
        Member member = memberRepository.findByNameAndEmail(req.name().trim(), req.email().trim().toLowerCase())
                .orElseThrow(() -> ApiException.notFound("일치하는 회원 정보가 없습니다."));
        return new FindIdResponse(mask(member.getLoginId()));
    }

    @Transactional
    public void requestPasswordReset(ResetRequest req) {
        Member member = memberRepository.findByLoginIdAndEmail(req.loginId().trim(), req.email().trim().toLowerCase())
                .orElseThrow(() -> ApiException.notFound("일치하는 회원 정보가 없습니다."));
        String code = Hashes.sixDigitCode();
        resetCodeRepository.save(new PasswordResetCode(member, Hashes.sha256(code), OffsetDateTime.now().plusMinutes(10)));
        mailService.send(member.getEmail(), "[수성보] 비밀번호 재설정 인증코드",
                member.getName() + "님, 인증코드는 " + code + " 입니다.\n10분 안에 입력해 주세요.");
    }

    @Transactional(noRollbackFor = ApiException.class)
    public void confirmPasswordReset(ResetConfirmRequest req) {
        Member member = memberRepository.findByLoginId(req.loginId().trim())
                .orElseThrow(() -> ApiException.badRequest("인증코드가 올바르지 않습니다."));
        PasswordResetCode code = resetCodeRepository.findFirstByMemberIdOrderByCreatedAtDesc(member.getId())
                .filter(PasswordResetCode::isUsable)
                .orElseThrow(() -> ApiException.badRequest("인증코드가 만료되었습니다. 다시 요청해 주세요."));
        if (!code.getCodeHash().equals(Hashes.sha256(req.code().trim()))) {
            code.fail(); // 틀린 횟수 기록 (롤백되지 않도록 noRollbackFor 지정)
            throw ApiException.badRequest("인증코드가 올바르지 않습니다.");
        }
        code.use();
        member.changePassword(passwordEncoder.encode(req.newPassword()));
        refreshTokenRepository.deleteAllByMemberId(member.getId()); // 다른 기기 로그아웃
    }

    private TokenResponse issueTokens(Member member, OffsetDateTime refreshExpiresAt) {
        String refresh = Hashes.randomToken();
        refreshTokenRepository.save(new RefreshToken(member, Hashes.sha256(refresh), refreshExpiresAt));
        return new TokenResponse(jwtProvider.createAccessToken(member.getId()), refresh, refreshExpiresAt,
                MemberResponse.of(member));
    }

    /** ssbclub -> ssb**** */
    private String mask(String loginId) {
        int visible = Math.max(2, loginId.length() / 2);
        return loginId.substring(0, visible) + "*".repeat(loginId.length() - visible);
    }
}
