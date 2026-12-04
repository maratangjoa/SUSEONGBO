package com.ssb.scheduler.domain.meetup;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface MeetupRepository extends JpaRepository<Meetup, Long> {

    /** 참여 신청 시 동시에 여러 명이 눌러도 정원을 넘지 않도록 행 잠금 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Meetup m where m.id = :id")
    Optional<Meetup> findByIdForUpdate(@Param("id") Long id);

    @Query("select distinct m from Meetup m left join fetch m.host "
            + "where m.status <> com.ssb.scheduler.domain.meetup.MeetupStatus.CANCELED "
            + "and m.meetupDate between :from and :to")
    List<Meetup> findActiveInRange(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
