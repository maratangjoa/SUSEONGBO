package com.ssb.scheduler.domain.member;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByEmailIgnoreCase(String email);

    boolean existsByName(String name);

    /** 회원 삭제 (참여·알림 등은 DB 에서 함께 삭제, 지난 벙의 주최자는 빈칸으로) */
    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from Member m where m.id = :id")
    void hardDelete(@Param("id") Long id);

    List<Member> findByStatusOrderByNameAsc(MemberStatus status);

    List<Member> findByStatusOrderByCreatedAtAsc(MemberStatus status);

    long countByStatus(MemberStatus status);

    /** 방장·부방장 id (활동 중) */
    @Query("select m.id from Member m where m.status = com.ssb.scheduler.domain.member.MemberStatus.ACTIVE "
            + "and m.role <> com.ssb.scheduler.domain.member.Role.MEMBER")
    List<Long> findManagerIds();

    /** 알림 대상: 활동 중인 회원 id 전체 */
    @Query("select m.id from Member m where m.status = :status")
    List<Long> findIdsByStatus(@Param("status") MemberStatus status);
}
