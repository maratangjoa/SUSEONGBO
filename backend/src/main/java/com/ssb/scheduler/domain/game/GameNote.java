package com.ssb.scheduler.domain.game;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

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

/** 내 게임 메모 (본인만 봄). 벙에 출석하면 벙 제목으로 자동 추가 */
@Entity
@Table(name = "game_notes")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GameNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id")
    private Member member;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(length = 1000)
    private String content;

    @Column(name = "played_on")
    private LocalDate playedOn;

    /** 자동 추가된 메모의 원본 벙 */
    @Column(name = "meetup_id")
    private Long meetupId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public GameNote(Member member, String title, String content, LocalDate playedOn) {
        this.member = member;
        this.title = title;
        this.content = content;
        this.playedOn = playedOn;
    }

    public void update(String title, String content, LocalDate playedOn) {
        this.title = title;
        this.content = content;
        this.playedOn = playedOn;
    }
}
