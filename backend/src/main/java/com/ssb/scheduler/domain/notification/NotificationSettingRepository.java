package com.ssb.scheduler.domain.notification;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationSettingRepository extends JpaRepository<NotificationSetting, Long> {

    List<NotificationSetting> findByMemberId(Long memberId);

    Optional<NotificationSetting> findByMemberIdAndType(Long memberId, NotificationType type);

    /** 대상자 중 이 종류를 꺼 둔 회원 id */
    @Query("select s.member.id from NotificationSetting s "
            + "where s.type = :type and s.enabled = false and s.member.id in :ids")
    List<Long> findDisabledMemberIds(@Param("type") NotificationType type, @Param("ids") Collection<Long> ids);
}
