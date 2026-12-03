package com.ssb.scheduler.domain.official;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 공식일정(날짜 단위).
 * 누가 여는 일정이 아니라, 그날 원하는 시간에 모여 아무 게임이나 하는 자유 모임.
 * 그 날짜에 처음 누군가 참여를 등록하면 자동으로 만들어지고, 그날의 방 번호를 담는다.
 */
@Entity
@Table(name = "official_schedules")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OfficialSchedule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "schedule_date", nullable = false)
    private LocalDate scheduleDate;

    /** 방 번호 (장소는 항상 같음). 비어 있으면 '방 미정' */
    @Column(length = 30)
    private String room;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public OfficialSchedule(LocalDate scheduleDate) {
        this.scheduleDate = scheduleDate;
    }

    public void changeRoom(String room) {
        this.room = room;
    }
}
