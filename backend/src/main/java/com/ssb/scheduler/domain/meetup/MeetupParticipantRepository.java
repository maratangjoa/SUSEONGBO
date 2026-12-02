package com.ssb.scheduler.domain.meetup;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MeetupParticipantRepository extends JpaRepository<MeetupParticipant, Long> {

    /** 확정 참여자만 (캘린더·참여 현황용) */
    @Query("select p from MeetupParticipant p join fetch p.meetup m join fetch p.member "
            + "where m.status <> com.ssb.scheduler.domain.meetup.MeetupStatus.CANCELED "
            + "and p.status = com.ssb.scheduler.domain.meetup.ParticipantStatus.CONFIRMED "
            + "and m.meetupDate between :from and :to")
    List<MeetupParticipant> findAllInRange(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** 본인 행 (신청 대기 포함. 통계는 서비스에서 확정만 계산) */
    @Query("select p from MeetupParticipant p join fetch p.meetup m "
            + "where p.member.id = :memberId and p.guestName is null "
            + "and m.status <> com.ssb.scheduler.domain.meetup.MeetupStatus.CANCELED "
            + "and m.meetupDate between :from and :to")
    List<MeetupParticipant> findSelfInRange(@Param("memberId") Long memberId,
                                            @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select p.member.id, max(m.meetupDate) from MeetupParticipant p join p.meetup m "
            + "where p.guestName is null and p.status = com.ssb.scheduler.domain.meetup.ParticipantStatus.CONFIRMED "
            + "and m.status <> com.ssb.scheduler.domain.meetup.MeetupStatus.CANCELED "
            + "and m.meetupDate <= :today group by p.member.id")
    List<Object[]> lastDatePerMember(@Param("today") LocalDate today);

    @Query("select p.member.id, count(p) from MeetupParticipant p join p.meetup m "
            + "where p.guestName is null and p.status = com.ssb.scheduler.domain.meetup.ParticipantStatus.CONFIRMED "
            + "and m.status <> com.ssb.scheduler.domain.meetup.MeetupStatus.CANCELED "
            + "and m.meetupDate between :from and :to group by p.member.id")
    List<Object[]> countPerMember(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** 강퇴·탈퇴 시 앞으로의 참여 취소용 (신청 대기 포함) */
    @Query("select p from MeetupParticipant p join fetch p.meetup m "
            + "where p.member.id = :memberId and m.meetupDate >= :from")
    List<MeetupParticipant> findUpcomingOf(@Param("memberId") Long memberId, @Param("from") LocalDate from);
}
