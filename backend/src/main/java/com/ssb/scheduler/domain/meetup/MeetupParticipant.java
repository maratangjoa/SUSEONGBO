package com.ssb.scheduler.domain.meetup;

import java.time.OffsetDateTime;

import org.hibernate.annotations.CreationTimestamp;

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

/** 개별 일정 참여자(신청 대기 + 확정). guestName 이 있으면 member 가 데려온 게스트 */
@Entity
@Table(name = "meetup_participants")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MeetupParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "meetup_id")
    private Meetup meetup;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id")
    private Member member;

    @Column(name = "guest_name", length = 20)
    private String guestName;

    @Column(name = "guest_birth_year")
    private Short guestBirthYear;

    @Column(name = "guest_gender", length = 1)
    private String guestGender;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ParticipantStatus status = ParticipantStatus.PENDING;

    @Column(name = "decided_at")
    private OffsetDateTime decidedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public static MeetupParticipant self(Meetup meetup, Member member, ParticipantStatus status) {
        MeetupParticipant p = new MeetupParticipant();
        p.meetup = meetup;
        p.member = member;
        p.status = status;
        if (status == ParticipantStatus.CONFIRMED) {
            p.decidedAt = OffsetDateTime.now();
        }
        return p;
    }

    public static MeetupParticipant guest(Meetup meetup, Member inviter, String name, Short birthYear, String gender,
                                          ParticipantStatus status) {
        MeetupParticipant p = self(meetup, inviter, status);
        p.guestName = name;
        p.guestBirthYear = birthYear;
        p.guestGender = gender;
        return p;
    }

    public void confirm() {
        this.status = ParticipantStatus.CONFIRMED;
        this.decidedAt = OffsetDateTime.now();
    }

    public boolean isConfirmed() {
        return status == ParticipantStatus.CONFIRMED;
    }

    public boolean isGuest() {
        return guestName != null;
    }
}
