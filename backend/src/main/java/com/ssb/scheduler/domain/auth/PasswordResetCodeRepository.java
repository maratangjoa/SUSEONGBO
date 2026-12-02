package com.ssb.scheduler.domain.auth;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PasswordResetCodeRepository extends JpaRepository<PasswordResetCode, Long> {

    /** 가장 최근에 발급된 코드 */
    Optional<PasswordResetCode> findFirstByMemberIdOrderByCreatedAtDesc(Long memberId);
}
