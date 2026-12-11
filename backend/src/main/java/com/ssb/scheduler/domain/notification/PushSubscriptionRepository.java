package com.ssb.scheduler.domain.notification;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    Optional<PushSubscription> findByEndpoint(String endpoint);

    @Query("select s from PushSubscription s where s.member.id in :memberIds")
    List<PushSubscription> findByMemberIds(@Param("memberIds") Collection<Long> memberIds);

    long countByMemberId(Long memberId);

    @Modifying
    @Query("delete from PushSubscription s where s.endpoint = :endpoint")
    void deleteByEndpoint(@Param("endpoint") String endpoint);

    /** 만료된 기기 구독 한 번에 정리 (푸시 발송 스레드에서 호출, 자체 트랜잭션) */
    @Transactional
    @Modifying
    @Query("delete from PushSubscription s where s.endpoint in :endpoints")
    void deleteByEndpointIn(@Param("endpoints") Collection<String> endpoints);

    @Modifying
    @Query("delete from PushSubscription s where s.member.id = :memberId")
    void deleteAllByMemberId(@Param("memberId") Long memberId);
}
