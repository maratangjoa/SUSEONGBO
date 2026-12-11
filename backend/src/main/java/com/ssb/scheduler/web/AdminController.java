package com.ssb.scheduler.web;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssb.scheduler.domain.member.MemberStatus;
import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.service.AdminService;
import com.ssb.scheduler.web.dto.AdminDtos.AdminMemberItem;
import com.ssb.scheduler.web.dto.AdminDtos.FormerItem;
import com.ssb.scheduler.web.dto.AdminDtos.OfficialItem;
import com.ssb.scheduler.web.dto.AdminDtos.Summary;
import com.ssb.scheduler.web.dto.AuthDtos.MessageResponse;
import com.ssb.scheduler.web.dto.NotificationDtos.BroadcastRequest;
import com.ssb.scheduler.web.dto.ScheduleDtos.MeetupResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 관리자 페이지 API — 방장(OWNER)·부방장(MANAGER) 전용 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasAnyRole('OWNER','MANAGER')")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final com.ssb.scheduler.service.AttendanceService attendanceService;
    private final com.ssb.scheduler.service.DormancyService dormancyService;
    private final com.ssb.scheduler.service.PushSender pushSender;
    private final com.ssb.scheduler.domain.notification.PushSubscriptionRepository pushSubscriptionRepository;
    private final com.ssb.scheduler.domain.notification.PushJobRepository pushJobRepository;

    @GetMapping("/summary")
    public Summary summary() {
        return adminService.summary();
    }

    @GetMapping("/members")
    public List<AdminMemberItem> members(@RequestParam(defaultValue = "ACTIVE") MemberStatus status) {
        return adminService.members(status);
    }

    /** 이전 회원(탈퇴·추방·가입 거절) 목록 */
    @GetMapping("/former-members")
    public List<FormerItem> formerMembers() {
        return adminService.formerMembers();
    }

    /** 재가입 허용: 이전 회원 기록 삭제 (피치 못할 사정으로 문의가 온 경우) */
    @DeleteMapping("/former-members/{id}")
    public MessageResponse allowRejoin(@PathVariable Long id) {
        adminService.allowRejoin(id);
        return new MessageResponse("기록을 지웠어요. 이제 같은 이메일로 다시 가입할 수 있어요.");
    }

    @GetMapping("/official-schedules")
    public List<OfficialItem> officials(@RequestParam int year, @RequestParam int month) {
        return adminService.officials(year, month);
    }

    @GetMapping("/meetups")
    public List<MeetupResponse> meetups(@AuthenticationPrincipal AuthMember me) {
        return adminService.meetups(me.id());
    }

    /** 휴대폰 푸시 상태: 켜짐 여부, 등록된 기기 수, 최근 24시간 발송 현황, 최근 실패 5건 (원인 확인용) */
    @GetMapping("/push-status")
    public PushStatus pushStatus() {
        java.time.OffsetDateTime from = java.time.OffsetDateTime.now(com.ssb.scheduler.common.Times.SEOUL).minusHours(24);
        java.util.Map<String, Long> counts = new java.util.LinkedHashMap<>();
        for (com.ssb.scheduler.domain.notification.PushJobStatus st : com.ssb.scheduler.domain.notification.PushJobStatus.values()) {
            counts.put(st.name(), 0L);
        }
        for (Object[] row : pushJobRepository.countByStatusSince(from)) {
            counts.put(row[0].toString(), ((Number) row[1]).longValue());
        }
        List<PushFailure> failures = pushJobRepository.recentFailures().stream()
                .map(j -> new PushFailure(j.getUpdatedAt(), j.getNotification().getTitle(), j.getLastCode(), j.getLastError()))
                .toList();
        return new PushStatus(pushSender.isEnabled(), pushSubscriptionRepository.count(), counts, failures);
    }

    public record PushStatus(boolean enabled, long devices, java.util.Map<String, Long> last24h, List<PushFailure> failures) {
    }

    public record PushFailure(java.time.OffsetDateTime at, String title, String code, String error) {
    }

    @PostMapping("/broadcast")
    public MessageResponse broadcast(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody BroadcastRequest req) {
        adminService.broadcast(me.id(), req.title().trim(), req.body(), req.link());
        return new MessageResponse("전체 회원에게 알림을 보냈습니다.");
    }

    // ---------- 출석·노쇼·휴면 ----------

    /** 노쇼 신고 (대기 중 먼저) */
    @GetMapping("/noshow-reports")
    public List<com.ssb.scheduler.web.dto.AttendanceDtos.NoshowReportItem> noshowReports() {
        return attendanceService.reports();
    }

    @PatchMapping("/noshow-reports/{id}/accept")
    public MessageResponse acceptReport(@AuthenticationPrincipal AuthMember me, @PathVariable Long id) {
        attendanceService.acceptReport(me, id);
        return new MessageResponse("노쇼로 확정하고 출석을 취소했어요.");
    }

    @PatchMapping("/noshow-reports/{id}/dismiss")
    public MessageResponse dismissReport(@AuthenticationPrincipal AuthMember me, @PathVariable Long id) {
        attendanceService.dismissReport(me, id);
        return new MessageResponse("신고를 기각했어요. 출석은 그대로 유지됩니다.");
    }

    /** 회원별 출석 기록 (최근 50건) */
    @GetMapping("/members/{id}/attendances")
    public List<com.ssb.scheduler.web.dto.AttendanceDtos.AttendanceItem> attendances(@PathVariable Long id) {
        return attendanceService.memberAttendances(id);
    }

    @PatchMapping("/attendances/{id}/cancel")
    public MessageResponse cancelAttendance(@AuthenticationPrincipal AuthMember me, @PathVariable Long id) {
        attendanceService.cancel(me, id);
        return new MessageResponse("출석을 취소했어요.");
    }

    @PatchMapping("/attendances/{id}/restore")
    public MessageResponse restoreAttendance(@PathVariable Long id) {
        attendanceService.restore(id);
        return new MessageResponse("출석을 되돌렸어요.");
    }

    /** 휴면 회원 (해제 요청한 사람 먼저) */
    @GetMapping("/dormant")
    public List<com.ssb.scheduler.web.dto.AttendanceDtos.DormantItem> dormant() {
        return dormancyService.dormantMembers();
    }

    @PatchMapping("/members/{id}/reactivate")
    public MessageResponse reactivate(@PathVariable Long id) {
        dormancyService.reactivate(id);
        return new MessageResponse("휴면을 해제했어요. 오늘부터 다시 30일이 시작됩니다.");
    }
}
