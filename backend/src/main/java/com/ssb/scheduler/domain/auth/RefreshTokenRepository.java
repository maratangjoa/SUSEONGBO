package com.ssb.scheduler.domain.auth;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from RefreshToken t where t.member.id = :memberId")
    void deleteAllByMemberId(@Param("memberId") Long memberId);

    /** 이 회원의 갱신 토큰 중 keepHash 하나만 남기고 삭제 */
    @Modifying
    @Query("delete from RefreshToken t where t.member.id = :memberId and t.tokenHash <> :keepHash")
    void deleteAllByMemberIdExcept(@Param("memberId") Long memberId, @Param("keepHash") String keepHash);

    @Modifying
    @Query("delete from RefreshToken t where t.expiresAt < :now")
    void deleteExpired(@Param("now") OffsetDateTime now);
}
