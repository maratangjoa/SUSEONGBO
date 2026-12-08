package com.ssb.scheduler.domain.game;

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

/** 회원이 보유한 보드게임 (프로필에 표시) */
@Entity
@Table(name = "member_games")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberGame {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id")
    private Member member;

    @Column(nullable = false, length = 50)
    private String name;

    public MemberGame(Member member, String name) {
        this.member = member;
        this.name = name;
    }
}
