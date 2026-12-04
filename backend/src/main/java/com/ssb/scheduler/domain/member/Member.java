package com.ssb.scheduler.domain.member;

import java.time.OffsetDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "members")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false, length = 20)
    private String name;

    @Column(name = "birth_year", nullable = false)
    private Short birthYear;

    /** M: 남, F: 여 */
    @Column(nullable = false, length = 1)
    private String gender;

    @Column(nullable = false, length = 100)
    private String email;

    /** 쉼표로 구분된 선호 게임 코드 (STRATEGY, PARTY, MAFIA, MURDER) */
    @Column(name = "preferred_games", length = 100)
    private String preferredGames;

    /** 기타 사항 (100자) */
    @Column(length = 100)
    private String bio;

    /** 추가 정보(선호 게임·기타 사항) 공개 여부 */
    @Column(name = "profile_public", nullable = false)
    private boolean profilePublic = true;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Role role = Role.MEMBER;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private MemberStatus status = MemberStatus.PENDING;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "last_login_at")
    private OffsetDateTime lastLoginAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    /** 이메일이 로그인 아이디 */
    public Member(String email, String passwordHash, String name, short birthYear, String gender,
                  String preferredGames) {
        this.passwordHash = passwordHash;
        this.name = name;
        this.birthYear = birthYear;
        this.gender = gender;
        this.email = email;
        this.preferredGames = preferredGames;
    }

    /** 본인 프로필 수정 (이름은 방장만 변경 가능하므로 제외) */
    public void updateProfile(short birthYear, String gender, String email, String preferredGames,
                              String bio, boolean profilePublic) {
        this.birthYear = birthYear;
        this.gender = gender;
        this.email = email;
        this.preferredGames = preferredGames;
        this.bio = bio;
        this.profilePublic = profilePublic;
    }

    /** 방장이 이름 변경 */
    public void changeName(String name) {
        this.name = name;
    }

    /** 화면 표시용 이름 */
    public String displayName() {
        return name;
    }

    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public void approve() {
        this.status = MemberStatus.ACTIVE;
        this.approvedAt = OffsetDateTime.now();
    }

    public void changeRole(Role role) {
        this.role = role;
    }

    public void markLogin() {
        this.lastLoginAt = OffsetDateTime.now();
    }

    public boolean isActive() {
        return status == MemberStatus.ACTIVE;
    }

    public boolean isManager() {
        return role == Role.OWNER || role == Role.MANAGER;
    }
}
