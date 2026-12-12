package com.ssb.scheduler.domain.official;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OfficialParticipationRepository extends JpaRepository<OfficialParticipation, Long> {

    @Query("select p from OfficialParticipation p join fetch p.member where p.officialSchedule.id = :scheduleId")
    List<OfficialParticipation> findAllWithMember(@Param("scheduleId") Long scheduleId);

    @Query("select p from OfficialParticipation p join fetch p.officialSchedule join fetch p.member "
            + "where p.officialSchedule.scheduleDate between :from and :to")
    List<OfficialParticipation> findAllInRange(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select p from OfficialParticipation p join fetch p.officialSchedule "
            + "where p.member.id = :memberId and p.guestName is null "
            + "and p.officialSchedule.scheduleDate between :from and :to")
    List<OfficialParticipation> findSelfInRange(@Param("memberId") Long memberId,
                                                @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** 회원별 마지막 참여 날짜 (오늘 이전) : [memberId, maxDate] */
    @Query("select p.member.id, max(p.officialSchedule.scheduleDate) from OfficialParticipation p "
            + "where p.guestName is null and p.officialSchedule.scheduleDate <= :today group by p.member.id")
    List<Object[]> lastDatePerMember(@Param("today") LocalDate today);

    /** 회원별 기간 내 참여 횟수 : [memberId, count] */
    @Query("select p.member.id, count(p) from OfficialParticipation p "
            + "where p.guestName is null and p.officialSchedule.scheduleDate between :from and :to group by p.member.id")
    List<Object[]> countPerMember(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Modifying
    @Query("delete from OfficialParticipation p where p.officialSchedule.id = :scheduleId and p.member.id = :memberId")
    void deleteMine(@Param("scheduleId") Long scheduleId, @Param("memberId") Long memberId);

    @Modifying
    @Query("delete from OfficialParticipation p where p.member.id = :memberId and p.officialSchedule.id in "
            + "(select s.id from OfficialSchedule s where s.scheduleDate >= :from)")
    void deleteUpcomingOf(@Param("memberId") Long memberId, @Param("from") LocalDate from);

    /** 1시간 전 알림 후보: 본인 참여(게스트 제외), 아직 안 보냄, 오늘·내일 */
    @Query("select p from OfficialParticipation p join fetch p.officialSchedule s join fetch p.member "
            + "where p.guestName is null and p.remindedAt is null and s.scheduleDate between :from and :to")
    List<OfficialParticipation> findReminderCandidates(@Param("from") java.time.LocalDate from,
                                                       @Param("to") java.time.LocalDate to);
}
