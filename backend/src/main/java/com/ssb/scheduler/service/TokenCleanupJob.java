package com.ssb.scheduler.service;

import java.time.OffsetDateTime;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.domain.auth.PasswordResetCodeRepository;
import com.ssb.scheduler.domain.auth.RefreshTokenRepository;

import lombok.RequiredArgsConstructor;

/** 매일 새벽 4시: 만료된 갱신 토큰, 하루 지난 인증코드 삭제 */
@Component
@RequiredArgsConstructor
public class TokenCleanupJob {

    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetCodeRepository resetCodeRepository;

    @Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul")
    @Transactional
    public void cleanup() {
        OffsetDateTime now = OffsetDateTime.now();
        refreshTokenRepository.deleteExpired(now);
        resetCodeRepository.deleteExpired(now.minusDays(1));
    }
}
