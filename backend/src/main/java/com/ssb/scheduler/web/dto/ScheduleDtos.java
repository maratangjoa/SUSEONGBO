package com.ssb.scheduler.web.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;

import com.ssb.scheduler.domain.meetup.MeetupCategory;
import com.ssb.scheduler.domain.meetup.MeetupStatus;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 공식일정 · 개별 일정 · 캘린더 관련 DTO */
public final class ScheduleDtos {

    private ScheduleDtos() {
    }

    // ---------- 공통 ----------

    /** birthYear: 뒤 2자리(예: 98) 또는 4자리. 서버에서 4자리로 변환. 응답은 4자리 */
    public record GuestDto(
            @NotBlank(message = "게스트 이름을 입력해 주세요.") @Size(max = 8, message = "게스트 이름은 8자 이하입니다.") String name,
            Integer birthYear,
            @Pattern(regexp = "^[MF]$", message = "게스트 성별을 선택해 주세요.") String gender) {
    }

    /** 화면 표기용 사람 정보 (예: 다혜/91/여) */
    public record PersonDto(Long memberId, String name, Integer birthYear, String gender, boolean guest,
                            String inviterName) {
    }

    // ---------- 공식일정 ----------

    public record ParticipationRequest(
            @NotNull(message = "참여 시작 시간을 입력해 주세요.") LocalTime startTime,
            @NotNull(message = "참여 종료 시간을 입력해 주세요.") LocalTime endTime,
            @Valid @Size(max = 5, message = "게스트는 5명까지 가능합니다.") List<GuestDto> guests) {
    }

    public record MyParticipation(LocalTime startTime, LocalTime endTime, List<GuestDto> guests) {
    }

    /** 공식일정(날짜 단위). id 가 null 이면 아직 아무도 참여하지 않은 날 */
    public record OfficialScheduleResponse(Long id, LocalDate date, String room, int participantCount,
                                           LocalTime firstStart, LocalTime lastEnd, MyParticipation myParticipation) {
    }

    // ---------- 개별 일정 ----------

    public record MeetupRequest(
            @NotNull(message = "분류를 선택해 주세요.") MeetupCategory category,
            @NotBlank(message = "게임/테마명을 입력해 주세요.") @Size(max = 30, message = "제목은 30자 이하입니다.") String title,
            @Size(max = 8, message = "GM 이름은 8자 이하입니다.") String gmName,
            @NotNull(message = "날짜를 선택해 주세요.") LocalDate date,
            @NotNull(message = "시작 시간을 입력해 주세요.") LocalTime startTime,
            @NotNull(message = "종료 시간을 입력해 주세요.") LocalTime endTime,
            @Size(max = 30, message = "방 번호는 30자 이하입니다.") String room,
            @NotNull(message = "모집 인원을 입력해 주세요.")
            @Min(value = 2, message = "모집 인원은 2명 이상입니다.")
            @Max(value = 30, message = "모집 인원은 30명 이하입니다.") Integer capacity,
            @Size(max = 2000, message = "설명은 2000자 이내입니다.") String description) {
    }

    /** 일정 참여자 한 줄 (확정 / 신청 대기 공통) */
    public record ParticipantDto(Long id, Long memberId, String name, Integer birthYear, String gender,
                                 boolean guest, String inviterName, Long inviterId, boolean host) {
    }

    public record MeetupStatusRequest(@NotNull MeetupStatus status) {
    }

    /** 방 번호만 빠르게 수정 (빈 값이면 '방 미정') */
    public record RoomRequest(@Size(max = 30, message = "방 번호는 30자 이하입니다.") String room) {
    }

    public record MeetupResponse(Long id, MeetupCategory category, String categoryLabel, String title,
                                 String gmName, LocalDate date, LocalTime startTime, LocalTime endTime,
                                 String room, int capacity, int participantCount, int remaining,
                                 MeetupStatus status, boolean recruiting, String description,
                                 PersonDto host, boolean mine, boolean joined, String myStatus,
                                 List<ParticipantDto> participants, int pendingCount, List<ParticipantDto> pending,
                                 OffsetDateTime createdAt) {
    }

    // ---------- 캘린더 ----------

    /** officialCount: 공식일정 참여 인원(게스트 포함), joinedOfficial: 내가 공식일정에 참여 */
    public record CalendarDay(LocalDate date, int officialCount, int meetupCount, boolean joinedOfficial,
                              boolean joinedMeetup) {
    }

    public record CalendarMonthResponse(int year, int month, List<CalendarDay> days) {
    }

    public record DayDetailResponse(LocalDate date, OfficialScheduleResponse official,
                                    List<MeetupResponse> meetups) {
    }

    public record TimelineBar(String kind, String title, LocalTime start, LocalTime end) {
    }

    public record TimelineRow(String name, Integer birthYear, String gender, boolean guest, String inviterName,
                              List<TimelineBar> bars) {
    }

    public record TimelineResponse(LocalDate date, int startHour, int endHour, List<TimelineRow> rows) {
    }

    // ---------- 홈 / 나의 일정 ----------

    public record DashboardResponse(LocalDate lastParticipationDate, long openCount, long closedCount,
                                    long myUpcomingCount) {
    }

    public record MyScheduleItem(String kind, Long id, LocalDate date, LocalTime startTime, LocalTime endTime,
                                 String title, String room, boolean hosted, boolean pending) {
    }

    // ---------- 공식일정: 오늘 가져올 게임 ----------

    /** 내가 가져올 게임 (최대 5개, 각 30자). 빈 목록이면 모두 지움 */
    public record BringGamesRequest(
            @NotNull @Size(max = 5, message = "가져올 게임은 5개까지 적을 수 있어요.")
            List<@Size(max = 30, message = "게임 이름은 30자 이하입니다.") String> games) {
    }

    public record BringerDto(Long memberId, String name, Integer birthYear, String gender) {
    }

    /** 게임 하나 + 그 게임을 가져오는 사람들 (같은 게임을 여러 명이 가져오면 한 줄로 묶음) */
    public record BringGameItem(String name, List<BringerDto> bringers) {
    }

    /** canEdit: 그날 참여 중이고 지난 날짜가 아니면 true */
    /** canManage: 방장·부방장이면 true (부적절한 게임 이름 삭제 가능) */
    public record BringGamesResponse(List<BringGameItem> games, List<String> mine, boolean canEdit, boolean canManage) {
    }
}
