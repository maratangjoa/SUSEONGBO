package com.ssb.scheduler.domain.member;

import java.time.LocalDate;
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

    /** 마지막 실제 출석일 (벙·공식일정 시작 2시간 뒤 자동 기록, 노쇼 확정 시 다시 계산) */
    @Column(name = "last_attended_on")
    private LocalDate lastAttendedOn;

    /** 휴면 계산 기준일: 가입 승인일·휴면 해제일·기능 오픈일 */
    @Column(name = "activity_base_on")
    private LocalDate activityBaseOn;

    /** 휴면 경고 단계: 0 없음, 1 2주 전 경고 보냄, 2 1주 전 경고 보냄 */
    @Column(name = "dormancy_warn_level", nullable = false)
    private short dormancyWarnLevel;

    @Column(name = "dormant_at")
    private OffsetDateTime dormantAt;

    /** 휴면 해제 요청 시각 (방장·부방장 승인 대기) */
    @Column(name = "release_requested_at")
    private OffsetDateTime releaseRequestedAt;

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
        this.activityBaseOn = com.ssb.scheduler.common.Times.today();
        this.dormancyWarnLevel = 0;
    }

    // ---------- 출석·휴면 ----------

    /** 휴면 규칙 적용 대상인가 (방장·부방장은 제외) */
    public boolean isDormancyExempt() {
        return isManager();
    }

    /** 휴면 기준일 = 마지막 출석일과 기준일(승인·해제·오픈) 중 늦은 날 */
    public LocalDate dormancyBaseDate() {
        LocalDate base = activityBaseOn != null ? activityBaseOn
                : approvedAt != null ? approvedAt.atZoneSameInstant(com.ssb.scheduler.common.Times.SEOUL).toLocalDate()
                : createdAt != null ? createdAt.atZoneSameInstant(com.ssb.scheduler.common.Times.SEOUL).toLocalDate()
                : com.ssb.scheduler.common.Times.today();
        return lastAttendedOn != null && lastAttendedOn.isAfter(base) ? lastAttendedOn : base;
    }

    /** 이 날까지 출석이 없으면 다음 날 휴면 */
    public LocalDate dormancyDeadline(int days) {
        return dormancyBaseDate().plusDays(days);
    }

    /** 출석 기록 반영 (더 최근일 때만) → 경고 단계 초기화 */
    public void recordAttendance(LocalDate date) {
        if (lastAttendedOn == null || date.isAfter(lastAttendedOn)) {
            this.lastAttendedOn = date;
        }
        this.dormancyWarnLevel = 0;
    }

    /** 출석 취소 후 다시 계산한 마지막 출석일 */
    public void resetLastAttended(LocalDate date) {
        this.lastAttendedOn = date;
    }

    public void markWarned(int level) {
        this.dormancyWarnLevel = (short) level;
    }

    public void makeDormant() {
        this.status = MemberStatus.DORMANT;
        this.dormantAt = OffsetDateTime.now();
        this.releaseRequestedAt = null;
        this.dormancyWarnLevel = 0;
    }

    public void requestRelease() {
        this.releaseRequestedAt = OffsetDateTime.now();
    }

    /** 휴면 해제: 오늘부터 다시 30일 */
    public void reactivate() {
        this.status = MemberStatus.ACTIVE;
        this.dormantAt = null;
        this.releaseRequestedAt = null;
        this.dormancyWarnLevel = 0;
        this.activityBaseOn = com.ssb.scheduler.common.Times.today();
    }

    public boolean isDormant() {
        return status == MemberStatus.DORMANT;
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
