package com.ssb.scheduler.domain.notice;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NoticeRepository extends JpaRepository<Notice, Long> {

    @EntityGraph(attributePaths = "author")
    List<Notice> findByCategoryOrderByPinnedDescCreatedAtDesc(NoticeCategory category);
}
