package com.ssb.scheduler.domain.former;

import java.time.OffsetDateTime;

import com.ssb.scheduler.domain.member.Member;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 이전 회원 (B 테이블): 탈퇴·추방·가입 거절된 회원의 최소 정보.
 * members 에서는 삭제하고, 재가입 차단 확인용으로 여기에만 남긴다.
 */
@Entity
@Table(name = "former_members")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FormerMember {

    /** 원래 회원번호 (members.id 그대로) */
    @Id
    private Long id;

    @Column(nullable = false, length = 20)
    private String name;

    @Column(nullable = false, length = 100)
    private String email;

    @Column(nullable = false, length = 1)
    private String gender;

    /** 나이는 해마다 바뀌므로 출생연도로 저장 */
    @Column(name = "birth_year", nullable = false)
    private Short birthYear;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private FormerStatus status;

    @Column(name = "removed_at", nullable = false)
    private OffsetDateTime removedAt;

    /** 처리한 관리자 회원번호 (본인 탈퇴는 null) */
    @Column(name = "removed_by")
    private Long removedBy;

    @Column(name = "joined_at")
    private OffsetDateTime joinedAt;

    public FormerMember(Member m, FormerStatus status, Long removedBy) {
        this.id = m.getId();
        this.name = m.getName();
        this.email = m.getEmail().toLowerCase();
        this.gender = m.getGender();
        this.birthYear = m.getBirthYear();
        this.status = status;
        this.removedAt = OffsetDateTime.now();
        this.removedBy = removedBy;
        this.joinedAt = m.getCreatedAt();
    }
}
