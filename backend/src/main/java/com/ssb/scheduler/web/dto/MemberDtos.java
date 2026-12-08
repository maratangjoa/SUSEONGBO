package com.ssb.scheduler.web.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;

import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberStatus;
import com.ssb.scheduler.domain.member.Role;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class MemberDtos {

    private MemberDtos() {
    }

    /** 선호 게임 장르 코드 (화면 순서). 프론트 utils/format.js GAME_OPTIONS 와 같아야 해요 */
    public static final List<String> GAME_CODES = List.of("STRATEGY", "PARTY", "MAFIA", "MURDER",
            "DEDUCTION", "TRICK_TAKING", "CLIMBING", "DEXTERITY", "ENGINE_BUILDING", "ROLL_WRITE", "COOP",
            "SET_COLLECTION", "DRAFTING", "TILE_PLACEMENT", "AUCTION", "DECK_BUILDING", "MYSTERY", "DUNGEON_CRAWLER");

    public static List<String> splitGames(String games) {
        if (games == null || games.isBlank()) {
            return List.of();
        }
        return Arrays.stream(games.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public static String joinGames(List<String> games) {
        if (games == null || games.isEmpty()) {
            return null;
        }
        // 정해진 장르 코드만 저장 (순서 고정, 중복 제거)
        List<String> valid = GAME_CODES.stream().filter(games::contains).toList();
        return valid.isEmpty() ? null : String.join(",", valid);
    }

    /** 내 정보 (이메일 포함) */
    public record MemberResponse(Long id, String name, int birthYear, String gender, String email,
                                 @Size(max = 20) List<@Size(max = 20) String> preferredGames, String bio, boolean profilePublic,
                                 Role role, MemberStatus status,
                                 LocalDate lastAttendedOn, LocalDate dormancyDeadline) {

        /** dormancyDeadline: 이 날까지 출석해야 휴면이 안 됨 (방장·부방장은 null) */
        public static MemberResponse of(Member m) {
            return new MemberResponse(m.getId(), m.getName(), m.getBirthYear(), m.getGender(),
                    m.getEmail(), splitGames(m.getPreferredGames()), m.getBio(), m.isProfilePublic(),
                    m.getRole(), m.getStatus(), m.getLastAttendedOn(),
                    m.isDormancyExempt() || !m.isActive() ? null
                            : m.dormancyDeadline(com.ssb.scheduler.service.DormancyService.LIMIT_DAYS));
        }
    }

    /** 다른 회원 프로필 보기. 비공개면 preferredGames·bio 는 null */
    public record ProfileView(Long id, String name, int birthYear, String gender, Role role, boolean profilePublic,
                              @Size(max = 20) List<@Size(max = 20) String> preferredGames, String bio,
                              List<String> ownedGames) {
    }

    /** 인원 명단 한 줄 */
    public record MemberListItem(Long id, String name, int birthYear, String gender, @Size(max = 20) List<@Size(max = 20) String> preferredGames,
                                 boolean profilePublic, Role role, MemberStatus status, LocalDate lastParticipationDate,
                                 long thisMonthCount, String email, OffsetDateTime joinedAt) {
    }

    /** 내 프로필 수정 (이름은 방장만 변경). email 이 null 이면 기존 값 유지 */
    public record ProfileUpdateRequest(
            @NotNull(message = "출생연도 뒤 2자리를 입력해 주세요.") Integer birthYear,
            @NotBlank @Pattern(regexp = "^[MF]$", message = "성별을 선택해 주세요.") String gender,
            @Email(message = "이메일 형식이 올바르지 않습니다.") @Size(max = 100, message = "이메일은 100자 이하입니다.") String email,
            @Size(max = 20) List<@Size(max = 20) String> preferredGames,
            @Size(max = 100, message = "기타 사항은 100자 이내입니다.") String bio,
            boolean profilePublic) {
    }

    public record NameChangeRequest(
            @NotBlank(message = "이름을 입력해 주세요.") @Size(max = 20, message = "이름은 20자 이하입니다.") String name) {
    }

    public record WithdrawRequest(@NotBlank(message = "비밀번호를 입력해 주세요.") @Size(max = 72) String password) {
    }

    public record PasswordChangeRequest(
            @NotBlank(message = "현재 비밀번호를 입력해 주세요.") @Size(max = 72) String currentPassword,
            @NotBlank @Size(min = 8, max = 72, message = "비밀번호는 8~72자입니다.") String newPassword) {
    }

    public record RoleChangeRequest(@NotNull Role role) {
    }

    public record MonthCount(String month, long count) {
    }

    public record StatsResponse(LocalDate lastParticipationDate, long thisMonthCount, List<MonthCount> recentMonths) {
    }
}
