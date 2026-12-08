package com.ssb.scheduler.web.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import com.ssb.scheduler.domain.member.MemberStatus;
import com.ssb.scheduler.domain.member.Role;

public final class AdminDtos {

    private AdminDtos() {
    }

    /** 관리자 대시보드 요약 */
    public record Summary(long activeMembers, long pendingMembers, long managers, long thisMonthParticipations,
                          long upcomingOfficials, long openMeetups, List<InactiveMember> inactiveMembers,
                          List<TopMember> topMembers) {
    }

    /** 오래 참여하지 않은 회원 (30일 이상 또는 기록 없음) */
    public record InactiveMember(Long id, String name, int birthYear, String gender, LocalDate lastParticipationDate,
                                 long daysSince, OffsetDateTime joinedAt) {
    }

    /** 이번 달 참여 상위 회원 */
    public record TopMember(Long id, String name, int birthYear, String gender, long count) {
    }

    /** 관리자용 회원 목록 한 줄 (이메일·최근 로그인 포함) */
    public record AdminMemberItem(Long id, String name, int birthYear, String gender, String email,
                                  Role role, MemberStatus status, LocalDate lastParticipationDate,
                                  long thisMonthCount, OffsetDateTime lastLoginAt, OffsetDateTime joinedAt,
                                  LocalDate lastAttendedOn, LocalDate dormancyDeadline, Long daysLeft,
                                  boolean dormancyExempt) {
    }

    /** 이전 회원(탈퇴·추방·가입 거절) 한 줄 */
    public record FormerItem(Long id, String name, String email, String gender, int birthYear, String status,
                             String statusLabel, OffsetDateTime removedAt, OffsetDateTime rejoinFrom) {
    }

    /** 공식일정(날짜별) 현황: 참여 인원, 가장 이른 시작~가장 늦은 종료 */
    public record OfficialItem(Long id, LocalDate date, String room, long participantCount, long guestCount,
                               String firstStart, String lastEnd) {
    }
}
