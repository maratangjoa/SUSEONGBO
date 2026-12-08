package com.ssb.scheduler.domain.official;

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
 * 공식일정에 회원이 '오늘 가져올 게임'.
 * 참여 행(official_participations)은 시간 수정 때 지우고 새로 만들어서, 게임은 (공식일정, 회원)에 묶는다.
 */
@Entity
@Table(name = "official_bring_games")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OfficialBringGame {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "official_schedule_id")
    private OfficialSchedule officialSchedule;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id")
    private Member member;

    @Column(nullable = false, length = 30)
    private String name;

    public OfficialBringGame(OfficialSchedule officialSchedule, Member member, String name) {
        this.officialSchedule = officialSchedule;
        this.member = member;
        this.name = name;
    }
}
