package com.ssb.scheduler.domain.game;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberGameRepository extends JpaRepository<MemberGame, Long> {

    List<MemberGame> findByMemberIdOrderByNameAsc(Long memberId);

    @Modifying(flushAutomatically = true)
    @Query("delete from MemberGame g where g.member.id = :memberId")
    void deleteAllOf(@Param("memberId") Long memberId);
}
