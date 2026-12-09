package com.ssb.scheduler.service;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.domain.former.FormerMember;
import com.ssb.scheduler.domain.former.FormerMemberRepository;
import com.ssb.scheduler.domain.member.MemberRepository;

/**
 * 이메일 사용 가능 여부: 회원 테이블 + 이전 회원 테이블을 둘 다 확인한다.
 * - 회원 테이블에 있으면: 이미 가입된 이메일
 * - 추방·가입 거절 기록이 있으면: 가입 불가 (관리자가 기록을 지우면 가능)
 * - 탈퇴 후 30일이 안 지났으면: 가입 불가
 * - 자주 쓰는 도메인의 오타(naver.ocm 등)면: 가입 불가 + 고친 주소 안내
 * - .com / .net 으로 끝나지 않으면: 유효하지 않은 이메일 (가입·이메일 변경 때만, 로그인은 그대로)
 */
@Component
public class EmailPolicy {

    public static final int REJOIN_DAYS = 30;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("M월 d일");

    private final MemberRepository memberRepository;
    private final FormerMemberRepository formerRepository;
    private final String adminContact;

    public EmailPolicy(MemberRepository memberRepository, FormerMemberRepository formerRepository,
                       @Value("${app.admin-contact:형원, 린아}") String adminContact) {
        this.memberRepository = memberRepository;
        this.formerRepository = formerRepository;
        this.adminContact = adminContact;
    }

    public static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    /** 쓸 수 없으면 이유와 함께 오류. selfId 는 본인 이메일 변경 시 본인 제외용 */
    public void checkAvailable(String email, Long selfId) {
        String e = normalize(email);
        String fixed = EmailTypo.suggest(e);
        if (fixed != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMAIL_TYPO",
                    "이메일 주소에 오타가 있는 것 같아요. 혹시 " + fixed + " 아닌가요?");
        }
        if (!EmailTypo.hasAllowedEnding(e)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMAIL_INVALID",
                    "유효하지 않은 이메일이에요. .com 또는 .net 으로 끝나는 주소만 쓸 수 있어요.");
        }
        memberRepository.findByEmailIgnoreCase(e).ifPresent(m -> {
            if (!m.getId().equals(selfId)) {
                throw ApiException.conflict("이미 가입된 이메일이에요.");
            }
        });
        List<FormerMember> history = formerRepository.findByEmail(e);
        for (FormerMember f : history) {
            if (f.getStatus().isPermanent()) {
                throw new ApiException(HttpStatus.FORBIDDEN, "EMAIL_BLOCKED",
                        "가입할 수 없는 이메일이에요. 문의: 관리자(" + adminContact + ")");
            }
        }
        if (!history.isEmpty()) {
            OffsetDateTime allowedFrom = history.get(0).getRemovedAt().plusDays(REJOIN_DAYS);
            if (OffsetDateTime.now().isBefore(allowedFrom)) {
                String day = allowedFrom.atZoneSameInstant(ZoneId.of("Asia/Seoul")).format(DATE);
                throw new ApiException(HttpStatus.FORBIDDEN, "REJOIN_WAIT",
                        "탈퇴 후 " + REJOIN_DAYS + "일 동안은 같은 이메일로 가입할 수 없어요. (" + day
                                + "부터 가능) 피치 못할 사정이 있다면 관리자(" + adminContact + ")에게 문의해 주세요.");
            }
        }
    }

    /** 가입 화면의 '중복 확인' 버튼용: 사용 가능이면 null, 아니면 이유 */
    public String reasonIfUnavailable(String email) {
        try {
            checkAvailable(email, null);
            return null;
        } catch (ApiException e) {
            return e.getMessage();
        }
    }
}
