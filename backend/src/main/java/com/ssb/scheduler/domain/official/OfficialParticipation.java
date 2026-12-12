package com.ssb.scheduler.domain.official;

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

/**
 * 공식일정 참여.
 * guestName 이 null 이면 회원 본인, 값이 있으면 member 가 데려온 게스트.
 */
@Entity
@Table(name = "official_participations")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OfficialParticipation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "official_schedule_id")
    private OfficialSchedule officialSchedule;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id")
    private Member member;

    @Column(name = "guest_name", length = 20)
    private String guestName;

    @Column(name = "guest_birth_year")
    private Short guestBirthYear;

    @Column(name = "guest_gender", length = 1)
    private String guestGender;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    /** 시작 1시간 전 알림을 보낸 시각 (참여 시간을 바꾸면 행을 새로 만들므로 자연히 비워짐) */
    @Column(name = "reminded_at")
    private OffsetDateTime remindedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public void markReminded(OffsetDateTime at) {
        this.remindedAt = at;
    }

    public static OfficialParticipation self(OfficialSchedule schedule, Member member, LocalTime start, LocalTime end) {
        OfficialParticipation p = new OfficialParticipation();
        p.officialSchedule = schedule;
        p.member = member;
        p.startTime = start;
        p.endTime = end;
        return p;
    }

    public static OfficialParticipation guest(OfficialSchedule schedule, Member inviter, String name,
                                              Short birthYear, String gender, LocalTime start, LocalTime end) {
        OfficialParticipation p = self(schedule, inviter, start, end);
        p.guestName = name;
        p.guestBirthYear = birthYear;
        p.guestGender = gender;
        return p;
    }

    public boolean isGuest() {
        return guestName != null;
    }
}
