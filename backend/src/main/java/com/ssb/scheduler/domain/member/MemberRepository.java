package com.ssb.scheduler.domain.member;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByLoginId(String loginId);

    Optional<Member> findByNameAndEmail(String name, String email);

    Optional<Member> findByLoginIdAndEmail(String loginId, String email);

    boolean existsByLoginId(String loginId);

    boolean existsByName(String name);

    boolean existsByEmail(String email);

    List<Member> findByStatusOrderByNameAsc(MemberStatus status);

    List<Member> findByStatusOrderByCreatedAtAsc(MemberStatus status);

    long countByStatus(MemberStatus status);

    /** 알림 대상: 활동 중인 회원 id 전체 */
    @Query("select m.id from Member m where m.status = :status")
    List<Long> findIdsByStatus(@Param("status") MemberStatus status);
}
