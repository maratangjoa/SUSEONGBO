package com.ssb.scheduler.domain.attendance;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import com.ssb.scheduler.domain.member.Member;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

/**
 * 출석 기록. 벙·공식일정 시작 2시간 뒤 자동으로 생긴다 (AttendanceJob).
 * 노쇼가 확정되면 canceledAt 이 채워지고 출석으로 치지 않는다.
 */
@Entity
@Table(name = "attendances")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id")
    private Member member;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 10)
    private AttendanceSource sourceType;

    /** 벙 id 또는 공식일정 id */
    @Column(name = "source_id", nullable = false)
    private Long sourceId;

    @Column(name = "attended_on", nullable = false)
    private LocalDate attendedOn;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(name = "canceled_at")
    private OffsetDateTime canceledAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "canceled_by")
    private Member canceledBy;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    public boolean isCanceled() {
        return canceledAt != null;
    }

    public void cancel(Member by) {
        this.canceledAt = OffsetDateTime.now();
        this.canceledBy = by;
    }

    public void restore() {
        this.canceledAt = null;
        this.canceledBy = null;
    }
}
