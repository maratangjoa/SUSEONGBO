package com.ssb.scheduler.domain.attendance;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    Optional<Attendance> findByMemberIdAndSourceTypeAndSourceId(Long memberId, AttendanceSource sourceType, Long sourceId);

    @Query("select a from Attendance a join fetch a.member "
            + "where a.sourceType = :type and a.sourceId = :sourceId order by a.member.name")
    List<Attendance> findBySource(@Param("type") AttendanceSource type, @Param("sourceId") Long sourceId);

    List<Attendance> findTop50ByMemberIdOrderByAttendedOnDescIdDesc(Long memberId);

    /** 취소되지 않은 출석 중 가장 최근 날짜 */
    @Query("select max(a.attendedOn) from Attendance a where a.member.id = :memberId and a.canceledAt is null")
    LocalDate findLastAttendedOn(@Param("memberId") Long memberId);
}
