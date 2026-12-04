package com.ssb.scheduler.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.OffsetDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.common.BirthYears;
import com.ssb.scheduler.common.Hashes;
import com.ssb.scheduler.common.Passwords;
import com.ssb.scheduler.domain.auth.PasswordResetCode;
import com.ssb.scheduler.domain.auth.PasswordResetCodeRepository;
import com.ssb.scheduler.domain.auth.RefreshToken;
import com.ssb.scheduler.domain.auth.RefreshTokenRepository;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.member.MemberStatus;
import com.ssb.scheduler.security.JwtProvider;
import com.ssb.scheduler.security.RateLimiter;
import com.ssb.scheduler.web.dto.AuthDtos.FindIdRequest;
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
    private final RateLimiter rateLimiter;
    private final long keepDays;
    private final long sessionHours;

    public AuthService(MemberRepository memberRepository, RefreshTokenRepository refreshTokenRepository,
                       PasswordResetCodeRepository resetCodeRepository, PasswordEncoder passwordEncoder,
                       JwtProvider jwtProvider, MailService mailService, RateLimiter rateLimiter,
                       @Value("${app.refresh.keep-days}") long keepDays,
                       @Value("${app.refresh.session-hours}") long sessionHours) {
        this.memberRepository = memberRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.resetCodeRepository = resetCodeRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtProvider = jwtProvider;
        this.mailService = mailService;
        this.rateLimiter = rateLimiter;
        this.keepDays = keepDays;
        this.sessionHours = sessionHours;
    }

    private static final String TOO_MANY = "요청이 너무 많아요. 잠시 후 다시 시도해 주세요.";

    @Transactional
    public void signup(SignupRequest req, String ip) {
        rateLimiter.check("signup:ip:" + ip, 10, Duration.ofHours(1), TOO_MANY);
        Passwords.checkLength(req.password());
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
    public boolean isLoginIdAvailable(String loginId, String ip) {
        rateLimiter.check("check-id:ip:" + ip, 30, Duration.ofMinutes(10), TOO_MANY);
        return loginId != null && !loginId.isBlank() && !memberRepository.existsByLoginId(loginId.trim());
    }

    /**
     * 로그인. 같은 아이디로 15분에 10번 틀리면 15분 동안 막고,
     * 같은 IP 에서는 15분에 30번까지만 시도할 수 있다 (비밀번호 맞히기 공격 방지).
     */
    @Transactional
    public TokenResponse login(LoginRequest req, String ip) {
        String loginId = req.loginId().trim();
        String failKey = "login-fail:id:" + loginId.toLowerCase();
        rateLimiter.check("login:ip:" + ip, 30, Duration.ofMinutes(15), TOO_MANY);
        rateLimiter.ensureBelow(failKey, 10, Duration.ofMinutes(15),
                "비밀번호를 여러 번 틀려 15분 동안 로그인이 제한됩니다. 비밀번호를 잊었다면 재설정해 주세요.");
        Member member = memberRepository.findByLoginId(loginId)
                .filter(m -> passwordEncoder.matches(req.password(), m.getPasswordHash()))
                .orElse(null);
        if (member == null) {
            rateLimiter.record(failKey);
            throw ApiException.unauthorized("BAD_CREDENTIALS", "아이디 또는 비밀번호가 올바르지 않습니다.");
        }
        rateLimiter.reset(failKey);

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

    /**
     * 아이디 찾기: 화면에 보여주지 않고 가입한 이메일로 보낸다.
     * 회원이 있든 없든 같은 응답 → 이름·이메일로 회원 여부를 알아낼 수 없음
     */
    @Transactional(readOnly = true)
    public void findId(FindIdRequest req, String ip) {
        rateLimiter.check("find-id:ip:" + ip, 10, Duration.ofHours(1), TOO_MANY);
        memberRepository.findByNameAndEmail(req.name().trim(), req.email().trim().toLowerCase())
                .filter(m -> m.isActive() || m.getStatus() == MemberStatus.PENDING)
                .ifPresent(m -> {
                    try {
                        rateLimiter.check("find-id:m:" + m.getId(), 3, Duration.ofHours(1), TOO_MANY);
                    } catch (ApiException limited) {
                        return; // 조용히 무시 (응답은 똑같이)
                    }
                    mailService.sendLater(m.getEmail(), "[수성보] 아이디 안내",
                            m.getName() + "님의 수성보 아이디는 " + m.getLoginId() + " 입니다.\n"
                                    + "본인이 요청하지 않았다면 이 메일은 무시하셔도 됩니다.");
                });
    }

    /**
     * 인증코드 메일 발송. 같은 IP 는 1시간에 10번까지.
     * 같은 회원은 1분에 1번·1시간에 5번만 실제 발송하고, 넘으면 조용히 건너뜀
     * (새 코드를 받으면 틀린 횟수가 초기화되므로, 발송 횟수를 막아야 코드 맞히기를 막을 수 있다).
     * 회원이 없어도 같은 응답 → 회원 여부를 알아낼 수 없음
     */
    @Transactional
    public void requestPasswordReset(ResetRequest req, String ip) {
        rateLimiter.check("reset-req:ip:" + ip, 10, Duration.ofHours(1), TOO_MANY);
        Member member = memberRepository.findByLoginIdAndEmail(req.loginId().trim(), req.email().trim().toLowerCase())
                .filter(m -> m.isActive() || m.getStatus() == MemberStatus.PENDING)
                .orElse(null);
        if (member == null) {
            return;
        }
        try {
            rateLimiter.check("reset-req:m1:" + member.getId(), 1, Duration.ofMinutes(1), TOO_MANY);
            rateLimiter.check("reset-req:m60:" + member.getId(), 5, Duration.ofHours(1), TOO_MANY);
        } catch (ApiException limited) {
            return;
        }
        String code = Hashes.sixDigitCode();
        resetCodeRepository.save(new PasswordResetCode(member, Hashes.sha256(code), OffsetDateTime.now().plusMinutes(10)));
        mailService.sendLater(member.getEmail(), "[수성보] 비밀번호 재설정 인증코드",
                member.getName() + "님, 인증코드는 " + code + " 입니다.\n10분 안에 입력해 주세요.\n"
                        + "본인이 요청하지 않았다면 이 메일은 무시하셔도 됩니다.");
    }

    @Transactional(noRollbackFor = ApiException.class)
    public void confirmPasswordReset(ResetConfirmRequest req, String ip) {
        rateLimiter.check("reset-confirm:ip:" + ip, 20, Duration.ofMinutes(15), TOO_MANY);
        Passwords.checkLength(req.newPassword());
        Member member = memberRepository.findByLoginId(req.loginId().trim())
                .orElseThrow(() -> ApiException.badRequest("인증코드가 올바르지 않습니다."));
        PasswordResetCode code = resetCodeRepository.findFirstByMemberIdOrderByCreatedAtDesc(member.getId())
                .filter(PasswordResetCode::isUsable)
                .orElseThrow(() -> ApiException.badRequest("인증코드가 만료되었습니다. 다시 요청해 주세요."));
        boolean same = MessageDigest.isEqual(code.getCodeHash().getBytes(StandardCharsets.UTF_8),
                Hashes.sha256(req.code().trim()).getBytes(StandardCharsets.UTF_8)); // 시간 차이로 추측 못 하게
        if (!same) {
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

}
