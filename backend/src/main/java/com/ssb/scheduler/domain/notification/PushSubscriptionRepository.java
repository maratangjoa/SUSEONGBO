package com.ssb.scheduler.domain.notification;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    Optional<PushSubscription> findByEndpoint(String endpoint);

    @Query("select s from PushSubscription s where s.member.id in :memberIds")
    List<PushSubscription> findByMemberIds(@Param("memberIds") Collection<Long> memberIds);

    long countByMemberId(Long memberId);

    @Modifying
    @Query("delete from PushSubscription s where s.endpoint = :endpoint")
    void deleteByEndpoint(@Param("endpoint") String endpoint);

    @Modifying
    @Query("delete from PushSubscription s where s.member.id = :memberId")
    void deleteAllByMemberId(@Param("memberId") Long memberId);
}
