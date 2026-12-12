package com.ssb.scheduler.domain.meetup;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.ssb.scheduler.domain.member.Member;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 개별 일정(벙) */
@Entity
@Table(name = "meetups")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Meetup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private MeetupCategory category;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(name = "gm_name", length = 20)
    private String gmName;

    @Column(name = "meetup_date", nullable = false)
    private LocalDate meetupDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    /** 방 번호 (장소는 항상 같음). 비어 있으면 '방 미정' */
    @Column(length = 30)
    private String room;

    @Column(nullable = false)
    private short capacity;

    @Column(columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "host_id") // 주최자 삭제 시 null (지난 벙 기록은 남김)
    private Member host;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private MeetupStatus status = MeetupStatus.OPEN;

    @OneToMany(mappedBy = "meetup", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<MeetupParticipant> participants = new ArrayList<>();

    /** 시작 1시간 전 알림을 보낸 시각 (날짜·시작 시간을 바꾸면 다시 보내도록 비움) */
    @Column(name = "reminded_at")
    private OffsetDateTime remindedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public Meetup(MeetupCategory category, String title, String gmName, LocalDate meetupDate,
                  LocalTime startTime, LocalTime endTime, String room, short capacity,
                  String description, Member host) {
        this.host = host;
        update(category, title, gmName, meetupDate, startTime, endTime, room, capacity, description);
    }

    public void update(MeetupCategory category, String title, String gmName, LocalDate meetupDate,
                       LocalTime startTime, LocalTime endTime, String room, short capacity,
                       String description) {
        if (!meetupDate.equals(this.meetupDate) || !startTime.equals(this.startTime)) {
            this.remindedAt = null; // 시간이 바뀌면 1시간 전 알림을 새 시간 기준으로 다시
        }
        this.category = category;
        this.title = title;
        this.gmName = gmName;
        this.meetupDate = meetupDate;
        this.startTime = startTime;
        this.endTime = endTime;
        this.room = room;
        this.capacity = capacity;
        this.description = description;
    }

    public void markReminded(OffsetDateTime at) {
        this.remindedAt = at;
    }

    public void changeRoom(String room) {
        this.room = room;
    }

    public void changeStatus(MeetupStatus status) {
        this.status = status;
    }

    /** 확정 인원 (정원 계산 기준) */
    public int participantCount() {
        return (int) participants.stream().filter(MeetupParticipant::isConfirmed).count();
    }

    public int pendingCount() {
        return participants.size() - participantCount();
    }

    public int remaining() {
        return Math.max(0, capacity - participantCount());
    }

    /** 실제로 참여 신청을 받을 수 있는지 (모집 중 + 자리 있음 + 날짜 안 지남) */
    /** 모집 중: 열려 있고, 자리가 남았고, 아직 시작 전 (시작한 벙은 참여 불가) */
    public boolean isRecruiting(LocalDateTime now) {
        return status == MeetupStatus.OPEN && remaining() > 0 && !hasStarted(now);
    }

    public LocalDateTime startAt() {
        return LocalDateTime.of(meetupDate, startTime);
    }

    /** 시작 시각이 지났는지 (한국 시각 기준 now 를 넘겨줌) */
    public boolean hasStarted(LocalDateTime now) {
        return !now.isBefore(startAt());
    }

    public boolean isHost(Long memberId) {
        return host != null && host.getId().equals(memberId); // 주최자가 탈퇴·추방되면 host 는 null
    }

    /** 신청 대기 포함, 이 회원 본인 행이 있는지 */
    public boolean hasMember(Long memberId) {
        return findSelf(memberId).isPresent();
    }

    public boolean isConfirmedMember(Long memberId) {
        return findSelf(memberId).map(MeetupParticipant::isConfirmed).orElse(false);
    }

    public java.util.Optional<MeetupParticipant> findSelf(Long memberId) {
        return participants.stream()
                .filter(p -> !p.isGuest() && p.getMember().getId().equals(memberId))
                .findFirst();
    }

    public java.util.Optional<MeetupParticipant> findParticipant(Long participantId) {
        return participants.stream().filter(p -> p.getId().equals(participantId)).findFirst();
    }

    public void removeParticipant(MeetupParticipant participant) {
        participants.remove(participant);
    }

    public void addParticipant(MeetupParticipant participant) {
        participants.add(participant);
    }

    /** 회원 본인 + 그 회원이 데려온 게스트 모두 제거 */
    public void removeMemberAndGuests(Long memberId) {
        participants.removeIf(p -> p.getMember().getId().equals(memberId));
    }
}
