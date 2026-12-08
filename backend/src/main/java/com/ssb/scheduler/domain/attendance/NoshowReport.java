package com.ssb.scheduler.domain.attendance;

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

/** 노쇼 신고: 같은 일정 참석자가 신고 → 방장·부방장이 확정(출석 취소) 또는 기각 */
@Entity
@Table(name = "noshow_reports")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NoshowReport {

    public enum Status { PENDING, ACCEPTED, DISMISSED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attendance_id")
    private Attendance attendance;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reporter_id")
    private Member reporter;

    @Column(length = 200)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by")
    private Member decidedBy;

    @Column(name = "decided_at")
    private OffsetDateTime decidedAt;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    public NoshowReport(Attendance attendance, Member reporter, String reason) {
        this.attendance = attendance;
        this.reporter = reporter;
        this.reason = reason;
    }

    public void decide(Status status, Member by) {
        this.status = status;
        this.decidedBy = by;
        this.decidedAt = OffsetDateTime.now();
    }
}
