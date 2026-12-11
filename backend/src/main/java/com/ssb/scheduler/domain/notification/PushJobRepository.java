package com.ssb.scheduler.domain.notification;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PushJobRepository extends JpaRepository<PushJob, Long> {

    /** 지금 보낼 차례인 작업 id (다른 일꾼이 잡은 행은 건너뜀) */
    @Query(value = "select id from push_jobs where status = 'PENDING' and next_attempt_at <= :now "
            + "order by id limit :limit for update skip locked", nativeQuery = true)
    List<Long> lockDue(@Param("now") OffsetDateTime now, @Param("limit") int limit);

    @Modifying
    @Query("update PushJob j set j.status = com.ssb.scheduler.domain.notification.PushJobStatus.PROCESSING, "
            + "j.updatedAt = :now where j.id in :ids")
    void markProcessing(@Param("ids") Collection<Long> ids, @Param("now") OffsetDateTime now);

    /** 보낼 내용(알림)과 기기 정보를 한 번에 */
    @Query("select j from PushJob j join fetch j.notification left join fetch j.subscription where j.id in :ids")
    List<PushJob> findWithDetails(@Param("ids") Collection<Long> ids);

    /** 서버가 보내는 도중 꺼져서 PROCESSING 에 멈춘 작업 → 다시 보낼 차례로 */
    @Modifying
    @Query("update PushJob j set j.status = com.ssb.scheduler.domain.notification.PushJobStatus.PENDING, "
            + "j.updatedAt = :now where j.status = com.ssb.scheduler.domain.notification.PushJobStatus.PROCESSING "
            + "and j.updatedAt < :before")
    int recoverStuck(@Param("before") OffsetDateTime before, @Param("now") OffsetDateTime now);

    /** 끝난 작업 정리 (SUCCESS·FAIL·SKIPPED·EXPIRED, 마지막 변경 후 기간이 지난 것) */
    @Modifying
    @Query("delete from PushJob j where j.status not in (com.ssb.scheduler.domain.notification.PushJobStatus.PENDING, "
            + "com.ssb.scheduler.domain.notification.PushJobStatus.PROCESSING) and j.updatedAt < :before")
    int deleteFinishedBefore(@Param("before") OffsetDateTime before);

    /** 상태별 개수 (관리자 화면) */
    @Query("select j.status, count(j) from PushJob j where j.createdAt >= :from group by j.status")
    List<Object[]> countByStatusSince(@Param("from") OffsetDateTime from);

    /** 최근 실패 (관리자 화면) */
    @Query("select j from PushJob j join fetch j.notification "
            + "where j.status = com.ssb.scheduler.domain.notification.PushJobStatus.FAIL order by j.updatedAt desc limit 5")
    List<PushJob> recentFailures();
}
