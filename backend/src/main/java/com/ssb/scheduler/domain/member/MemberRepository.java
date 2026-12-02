package com.ssb.scheduler.domain.member;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByLoginId(String loginId);

    Optional<Member> findByNameAndEmail(String name, String email);

    Optional<Member> findByLoginIdAndEmail(String loginId, String email);

    boolean existsByLoginId(String loginId);

    boolean existsByName(String name);

    boolean existsByEmail(String email);

    List<Member> findByStatusOrderByNameAsc(MemberStatus status);

    List<Member> findByStatusOrderByCreatedAtAsc(MemberStatus status);
}
