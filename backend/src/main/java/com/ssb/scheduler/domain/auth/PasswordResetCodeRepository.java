package com.ssb.scheduler.domain.auth;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PasswordResetCodeRepository extends JpaRepository<PasswordResetCode, Long> {

    /** 가장 최근에 발급된 코드 */
    Optional<PasswordResetCode> findFirstByMemberIdOrderByCreatedAtDesc(Long memberId);

    @Modifying
    @Query("delete from PasswordResetCode c where c.expiresAt < :before")
    void deleteExpired(@Param("before") OffsetDateTime before);
}
