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

/** 공식 일정 · 개별 일정 · 캘린더 관련 DTO */
public final class ScheduleDtos {

    private ScheduleDtos() {
    }

    // ---------- 공통 ----------

    /** birthYear: 뒤 2자리(예: 98) 또는 4자리. 서버에서 4자리로 변환. 응답은 4자리 */
    public record GuestDto(
            @NotBlank(message = "게스트 이름을 입력해 주세요.") @Size(max = 20) String name,
            Integer birthYear,
            @Pattern(regexp = "^[MF]$", message = "게스트 성별을 선택해 주세요.") String gender) {
    }

    /** 화면 표기용 사람 정보 (예: 다혜/91/여) */
    public record PersonDto(Long memberId, String name, Integer birthYear, String gender, boolean guest,
                            String inviterName) {
    }

    // ---------- 공식 일정 ----------

    public record OfficialScheduleRequest(
            @NotNull(message = "날짜를 선택해 주세요.") LocalDate date,
            @Size(max = 100) String title,
            @NotNull(message = "시작 시간을 입력해 주세요.") LocalTime startTime,
            @NotNull(message = "종료 시간을 입력해 주세요.") LocalTime endTime,
            @Size(max = 100) String location,
            @Size(max = 500) String memo) {
    }

    public record ParticipationRequest(
            @NotNull(message = "참여 시작 시간을 입력해 주세요.") LocalTime startTime,
            @NotNull(message = "참여 종료 시간을 입력해 주세요.") LocalTime endTime,
            @Valid @Size(max = 5, message = "게스트는 5명까지 가능합니다.") List<GuestDto> guests) {
    }

    public record MyParticipation(LocalTime startTime, LocalTime endTime, List<GuestDto> guests) {
    }

    public record OfficialScheduleResponse(Long id, LocalDate date, String title, LocalTime startTime,
                                           LocalTime endTime, String location, String memo,
                                           int participantCount, MyParticipation myParticipation) {
    }

    // ---------- 개별 일정 ----------

    public record MeetupRequest(
            @NotNull(message = "분류를 선택해 주세요.") MeetupCategory category,
            @NotBlank(message = "게임/테마명을 입력해 주세요.") @Size(max = 100) String title,
            @Size(max = 20) String gmName,
            @NotNull(message = "날짜를 선택해 주세요.") LocalDate date,
            @NotNull(message = "시작 시간을 입력해 주세요.") LocalTime startTime,
            @NotNull(message = "종료 시간을 입력해 주세요.") LocalTime endTime,
            @Size(max = 100) String location,
            @NotNull(message = "모집 인원을 입력해 주세요.")
            @Min(value = 2, message = "모집 인원은 2명 이상입니다.")
            @Max(value = 30, message = "모집 인원은 30명 이하입니다.") Integer capacity,
            String description) {
    }

    /** 일정 참여자 한 줄 (확정 / 신청 대기 공통) */
    public record ParticipantDto(Long id, Long memberId, String name, Integer birthYear, String gender,
                                 boolean guest, String inviterName, Long inviterId, boolean host) {
    }

    public record MeetupStatusRequest(@NotNull MeetupStatus status) {
    }

    public record MeetupResponse(Long id, MeetupCategory category, String categoryLabel, String title,
                                 String gmName, LocalDate date, LocalTime startTime, LocalTime endTime,
                                 String location, int capacity, int participantCount, int remaining,
                                 MeetupStatus status, boolean recruiting, String description,
                                 PersonDto host, boolean mine, boolean joined, String myStatus,
                                 List<ParticipantDto> participants, int pendingCount, List<ParticipantDto> pending,
                                 OffsetDateTime createdAt) {
    }

    // ---------- 캘린더 ----------

    public record CalendarDay(LocalDate date, boolean hasOfficial, int officialCount, int meetupCount,
                              boolean joined) {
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
                                 String title, String location, boolean hosted, boolean pending) {
    }
}
