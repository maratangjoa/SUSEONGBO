package com.ssb.scheduler.web.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import com.ssb.scheduler.domain.attendance.AttendanceSource;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class AttendanceDtos {

    private AttendanceDtos() {
    }

    /** 일정 화면용 출석 정보: 내가 출석했는지 + 신고 가능 여부 + 다른 참석자 */
    public record AttendanceContext(boolean attended, boolean canReport, List<AttendeeItem> attendees) {
    }

    public record AttendeeItem(Long memberId, String name, boolean canceled, boolean reportedByMe) {
    }

    public record NoshowRequest(@NotNull AttendanceSource type, @NotBlank @Size(max = 20) String ref,
                                @NotNull Long memberId, @Size(max = 100, message = "사유는 100자 이하입니다.") String reason) {
    }

    public record AttendanceItem(Long id, AttendanceSource type, Long sourceId, String title, LocalDate date,
                                 boolean canceled) {
    }

    public record NoshowReportItem(Long id, String status, Long attendanceId, Long memberId, String memberName,
                                   String title, AttendanceSource type, LocalDate date, String reporterName,
                                   String reason, OffsetDateTime createdAt, boolean attendanceCanceled) {
    }

    public record DormantItem(Long id, String name, int birthYear, String gender, String email,
                              LocalDate lastAttendedOn, OffsetDateTime dormantAt, OffsetDateTime releaseRequestedAt) {
    }

    public record ReleaseRequest(@NotBlank @Size(max = 100) String email, @NotBlank @Size(max = 100) String password) {
    }

    // ---------- 보유 게임·게임 메모 ----------

    public record GamesRequest(@NotNull @Size(max = 100) List<@NotBlank @Size(max = 30, message = "게임 이름은 30자 이하입니다.") String> games) {
    }

    public record NoteRequest(@NotBlank @Size(max = 40, message = "메모 제목은 40자 이하입니다.") String title, @Size(max = 1000) String content,
                              LocalDate playedOn) {
    }

    public record NoteItem(Long id, String title, String content, LocalDate playedOn, Long meetupId,
                           OffsetDateTime updatedAt) {
    }
}
