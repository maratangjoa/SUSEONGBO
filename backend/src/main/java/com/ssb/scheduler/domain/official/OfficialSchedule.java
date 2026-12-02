package com.ssb.scheduler.domain.official;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

import org.hibernate.annotations.CreationTimestamp;

import com.ssb.scheduler.domain.member.Member;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 공식 일정(정모). 날짜당 1건 */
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

    @Column(nullable = false, length = 100)
    private String title;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    /** 방 번호 (장소는 항상 같음). 비어 있으면 '방 미정' */
    @Column(length = 30)
    private String room;

    @Column(length = 500)
    private String memo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private Member createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public OfficialSchedule(LocalDate scheduleDate, String title, LocalTime startTime, LocalTime endTime,
                            String room, String memo, Member createdBy) {
        this.scheduleDate = scheduleDate;
        this.title = title;
        this.startTime = startTime;
        this.endTime = endTime;
        this.room = room;
        this.memo = memo;
        this.createdBy = createdBy;
    }

    public void changeRoom(String room) {
        this.room = room;
    }

    public void update(String title, LocalTime startTime, LocalTime endTime, String room, String memo) {
        this.title = title;
        this.startTime = startTime;
        this.endTime = endTime;
        this.room = room;
        this.memo = memo;
    }
}
