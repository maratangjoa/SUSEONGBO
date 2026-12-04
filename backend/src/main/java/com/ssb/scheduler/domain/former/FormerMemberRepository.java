package com.ssb.scheduler.domain.former;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FormerMemberRepository extends JpaRepository<FormerMember, Long> {

    @Query("select f from FormerMember f where lower(f.email) = lower(:email) order by f.removedAt desc")
    List<FormerMember> findByEmail(@Param("email") String email);

    List<FormerMember> findAllByOrderByRemovedAtDesc();
}
