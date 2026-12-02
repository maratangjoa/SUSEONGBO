package com.ssb.scheduler.domain.official;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OfficialScheduleRepository extends JpaRepository<OfficialSchedule, Long> {

    Optional<OfficialSchedule> findByScheduleDate(LocalDate date);

    boolean existsByScheduleDate(LocalDate date);

    List<OfficialSchedule> findByScheduleDateBetweenOrderByScheduleDateAsc(LocalDate from, LocalDate to);
}
