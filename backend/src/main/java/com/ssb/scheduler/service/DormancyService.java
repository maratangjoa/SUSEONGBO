package com.ssb.scheduler.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.auth.RefreshTokenRepository;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.member.MemberStatus;
import com.ssb.scheduler.domain.notification.NotificationType;
import com.ssb.scheduler.security.RateLimiter;
import com.ssb.scheduler.web.dto.AttendanceDtos.DormantItem;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 휴면 규칙 (방장·부방장 제외)
 * - 출석 기한 30일: 기준일(마지막 출석일·승인일·휴면 해제일 중 늦은 날) + 30일이 지나면 휴면
 * - 기한 2주 전, 1주 전에 경고 알림
 * - 휴면 전환 시 안내 메일, 로그인 차단(모든 기능 막힘)
 * - 본인이 해제 요청 → 방장·부방장 승인 → 오늘부터 다시 30일
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class DormancyService {

    public static final int LIMIT_DAYS = 30;
    public static final int WARN1_DAYS = 14;
    public static final int WARN2_DAYS = 7;

    private final MemberRepository memberRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final NotificationService notificationService;
    private final MailService mailService;
    private final RateLimiter rateLimiter;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.site-url:https://suseongbo.com}")
    private String siteUrl;

    /** 매일 오전 10시 (자동 출석 처리 뒤) */
    @Scheduled(cron = "0 5 10 * * *", zone = "Asia/Seoul")
    public void dailyJob() {
        int[] r = check(Times.today());
        log.info("휴면 점검: 경고 {}명, 휴면 전환 {}명", r[0], r[1]);
    }

    /** today 기준 경고·휴면 처리. [경고 수, 휴면 전환 수] (테스트에서 직접 호출) */
    public int[] check(LocalDate today) {
        int warned = 0;
        int dormant = 0;
        for (Member m : memberRepository.findByStatusOrderByNameAsc(MemberStatus.ACTIVE)) {
            if (m.isDormancyExempt()) {
                continue;
            }
            LocalDate deadline = m.dormancyDeadline(LIMIT_DAYS);
            long left = ChronoUnit.DAYS.between(today, deadline);
            if (left < 0) {
                m.makeDormant();
                refreshTokenRepository.deleteAllByMemberId(m.getId()); // 모든 기기 로그아웃
                mailService.sendLater(m.getEmail(), "[수성보] 휴면 계정으로 전환되었어요", dormantMail(m, deadline));
                dormant++;
            } else if (left <= WARN2_DAYS && m.getDormancyWarnLevel() < 2) {
                warn(m, deadline, left);
                m.markWarned(2);
                warned++;
            } else if (left <= WARN1_DAYS && left > WARN2_DAYS && m.getDormancyWarnLevel() < 1) {
                warn(m, deadline, left);
                m.markWarned(1);
                warned++;
            }
        }
        return new int[] { warned, dormant };
    }

    private void warn(Member m, LocalDate deadline, long left) {
        notificationService.notifyOne(m.getId(), NotificationType.DORMANCY_WARNING,
                "⏰ 휴면 전환 " + left + "일 전이에요",
                deadline.getMonthValue() + "/" + deadline.getDayOfMonth() + "까지 벙이나 공식일정에 참석하지 않으면 휴면 계정으로 바뀌어요.",
                "/meetups");
    }

    private String dormantMail(Member m, LocalDate deadline) {
        return m.getName() + "님, 안녕하세요. 수성보입니다.\n\n"
                + "마지막 출석 후 " + LIMIT_DAYS + "일 동안 벙·공식일정 참석 기록이 없어 "
                + "계정이 휴면 상태로 바뀌었어요. (출석 기한: " + deadline + ")\n\n"
                + "휴면 중에는 로그인과 모든 기능이 제한됩니다.\n"
                + "다시 이용하려면 " + siteUrl + " 에서 로그인한 뒤 '휴면 해제 요청'을 눌러 주세요.\n"
                + "방장·부방장이 확인하면 바로 다시 이용할 수 있어요.\n\n"
                + "※ 이 메일은 발신 전용입니다.";
    }

    /** (본인) 휴면 해제 요청: 로그인 대신 이메일·비밀번호로 본인 확인 */
    public String requestRelease(String email, String password, String ip) {
        rateLimiter.check("dormant-release:ip:" + ip, 10, java.time.Duration.ofHours(1),
                "요청이 너무 많아요. 잠시 후 다시 시도해 주세요.");
        Member m = memberRepository.findByEmailIgnoreCase(EmailPolicy.normalize(email))
                .filter(x -> passwordEncoder.matches(password, x.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("BAD_CREDENTIALS", "이메일 또는 비밀번호가 올바르지 않습니다."));
        if (!m.isDormant()) {
            throw new ApiException(HttpStatus.CONFLICT, "NOT_DORMANT", "휴면 계정이 아닙니다. 그대로 로그인해 주세요.");
        }
        if (m.getReleaseRequestedAt() != null) {
            return "이미 해제를 요청했어요. 방장·부방장이 확인하면 로그인할 수 있어요.";
        }
        m.requestRelease();
        notificationService.notify(memberRepository.findManagerIds(), null, NotificationType.DORMANT_RELEASE_REQUEST,
                "💤 휴면 해제 요청", m.getName() + "님이 휴면 해제를 요청했어요.", "/admin/members");
        return "휴면 해제를 요청했어요. 방장·부방장이 확인하면 로그인할 수 있어요.";
    }

    /** (방장·부방장) 휴면 회원 목록: 해제 요청한 사람 먼저 */
    @Transactional(readOnly = true)
    public List<DormantItem> dormantMembers() {
        return memberRepository.findByStatusOrderByNameAsc(MemberStatus.DORMANT).stream()
                .sorted(java.util.Comparator.comparing((Member m) -> m.getReleaseRequestedAt() == null)
                        .thenComparing(Member::getName))
                .map(m -> new DormantItem(m.getId(), m.getName(), m.getBirthYear(), m.getGender(), m.getEmail(),
                        m.getLastAttendedOn(), m.getDormantAt(), m.getReleaseRequestedAt()))
                .toList();
    }

    /** (방장·부방장) 휴면 해제 → 오늘부터 다시 30일, 안내 메일 */
    public void reactivate(Long memberId) {
        Member m = memberRepository.findById(memberId)
                .orElseThrow(() -> ApiException.notFound("회원을 찾을 수 없습니다."));
        if (!m.isDormant()) {
            throw ApiException.badRequest("휴면 회원이 아닙니다.");
        }
        m.reactivate();
        mailService.sendLater(m.getEmail(), "[수성보] 휴면이 해제되었어요",
                m.getName() + "님, 휴면이 해제되었어요. 이제 " + siteUrl + " 에 다시 로그인할 수 있어요.\n"
                        + "오늘부터 " + LIMIT_DAYS + "일 안에 벙이나 공식일정에 참석해 주세요.\n\n※ 이 메일은 발신 전용입니다.");
    }
}
