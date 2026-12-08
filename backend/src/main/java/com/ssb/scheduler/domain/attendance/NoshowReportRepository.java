package com.ssb.scheduler.domain.attendance;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NoshowReportRepository extends JpaRepository<NoshowReport, Long> {

    boolean existsByAttendanceIdAndReporterId(Long attendanceId, Long reporterId);

    /** 대기 중 신고 + 최근 처리 50건 (관리자 화면) */
    @Query("select r from NoshowReport r join fetch r.attendance a join fetch a.member left join fetch r.reporter "
            + "order by case when r.status = com.ssb.scheduler.domain.attendance.NoshowReport.Status.PENDING then 0 else 1 end, "
            + "r.createdAt desc")
    List<NoshowReport> findForAdmin(org.springframework.data.domain.Pageable page);

    List<NoshowReport> findByAttendanceIdAndStatus(Long attendanceId, NoshowReport.Status status);

    /** 내가 이미 신고한 출석 id 들 */
    @Query("select r.attendance.id from NoshowReport r where r.reporter.id = :reporterId and r.attendance.id in :ids")
    List<Long> findReportedAttendanceIds(@Param("reporterId") Long reporterId, @Param("ids") Collection<Long> ids);
}
