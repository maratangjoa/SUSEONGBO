package com.ssb.scheduler.domain.official;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OfficialBringGameRepository extends JpaRepository<OfficialBringGame, Long> {

    @Query("select g from OfficialBringGame g join fetch g.member where g.officialSchedule.id = :scheduleId order by g.id")
    List<OfficialBringGame> findAllWithMember(@Param("scheduleId") Long scheduleId);

    @Modifying(flushAutomatically = true)
    @Query("delete from OfficialBringGame g where g.officialSchedule.id = :scheduleId and g.member.id = :memberId")
    void deleteMine(@Param("scheduleId") Long scheduleId, @Param("memberId") Long memberId);
}
