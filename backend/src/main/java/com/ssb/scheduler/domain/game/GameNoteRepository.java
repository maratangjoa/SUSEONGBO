package com.ssb.scheduler.domain.game;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GameNoteRepository extends JpaRepository<GameNote, Long> {

    List<GameNote> findByMemberIdOrderByPlayedOnDescUpdatedAtDesc(Long memberId);

    Optional<GameNote> findByIdAndMemberId(Long id, Long memberId);

    long countByMemberId(Long memberId);
}
