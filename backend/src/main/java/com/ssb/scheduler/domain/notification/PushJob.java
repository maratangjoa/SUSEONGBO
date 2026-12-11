package com.ssb.scheduler.domain.notification;

import java.time.OffsetDateTime;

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

/** 푸시 발송 작업: 알림 1건 × 기기 1대 */
@Entity
@Table(name = "push_jobs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PushJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "notification_id")
    private AppNotification notification;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subscription_id")
    private PushSubscription subscription;

    @Column(name = "meetup_id")
    private Long meetupId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private PushJobStatus status = PushJobStatus.PENDING;

    @Column(nullable = false)
    private short attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private OffsetDateTime nextAttemptAt;

    @Column(name = "last_code", length = 10)
    private String lastCode;

    @Column(name = "last_error", length = 200)
    private String lastError;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public PushJob(AppNotification notification, PushSubscription subscription, Long meetupId, OffsetDateTime now) {
        this.notification = notification;
        this.subscription = subscription;
        this.meetupId = meetupId;
        this.nextAttemptAt = now;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** 결과 기록. next 가 있으면 PENDING 으로 되돌려 그 시각에 다시 시도 */
    public void record(PushJobStatus status, boolean attempted, String code, String error,
                       OffsetDateTime next, OffsetDateTime now) {
        this.status = status;
        if (attempted) {
            this.attempts++;
        }
        this.lastCode = code;
        this.lastError = error == null ? null : (error.length() > 200 ? error.substring(0, 200) : error);
        if (next != null) {
            this.nextAttemptAt = next;
        }
        this.updatedAt = now;
    }
}
