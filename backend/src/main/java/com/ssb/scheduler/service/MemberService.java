package com.ssb.scheduler.service;

import java.text.Collator;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.common.BirthYears;
import com.ssb.scheduler.common.Hashes;
import com.ssb.scheduler.common.Passwords;
import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.auth.RefreshTokenRepository;
import com.ssb.scheduler.domain.former.FormerMember;
import com.ssb.scheduler.domain.former.FormerMemberRepository;
import com.ssb.scheduler.domain.former.FormerStatus;
import com.ssb.scheduler.domain.meetup.MeetupParticipant;
import com.ssb.scheduler.domain.meetup.MeetupParticipantRepository;
import com.ssb.scheduler.domain.meetup.MeetupStatus;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.member.MemberStatus;
import com.ssb.scheduler.domain.member.Role;
import com.ssb.scheduler.domain.notification.PushSubscriptionRepository;
import com.ssb.scheduler.domain.official.OfficialParticipationRepository;
import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.web.dto.MemberDtos;
import com.ssb.scheduler.web.dto.MemberDtos.MemberListItem;
import com.ssb.scheduler.web.dto.MemberDtos.MemberResponse;
import com.ssb.scheduler.web.dto.MemberDtos.PasswordChangeRequest;
import com.ssb.scheduler.web.dto.MemberDtos.ProfileUpdateRequest;
import com.ssb.scheduler.web.dto.MemberDtos.ProfileView;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class MemberService {

    private static final Collator KOREAN = Collator.getInstance(Locale.KOREAN);

    private final MemberRepository memberRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final OfficialParticipationRepository officialParticipationRepository;
    private final MeetupParticipantRepository meetupParticipantRepository;
    private final StatsService statsService;
    private final PasswordEncoder passwordEncoder;
    private final PushSubscriptionRepository pushSubscriptionRepository;
    private final FormerMemberRepository formerMemberRepository;
    private final EmailPolicy emailPolicy;
    private final jakarta.persistence.EntityManager entityManager;
    private final com.ssb.scheduler.domain.game.MemberGameRepository memberGameRepository;

    public Member get(Long id) {
        return memberRepository.findById(id).orElseThrow(() -> ApiException.notFound("회원을 찾을 수 없습니다."));
    }

    @Transactional(readOnly = true)
    public MemberResponse me(Long id) {
        return MemberResponse.of(get(id));
    }

    /** 내 프로필 수정. 이름은 방장만 바꿀 수 있어 제외 */
    public MemberResponse updateProfile(Long id, ProfileUpdateRequest req) {
        Member m = get(id);
        String email = req.email() == null || req.email().isBlank() ? m.getEmail() : EmailPolicy.normalize(req.email());
        if (!m.getEmail().equalsIgnoreCase(email)) {
            emailPolicy.checkAvailable(email, id); // 회원·이전 회원 테이블 모두 확인 (이메일 = 로그인 아이디)
        }
        String bio = req.bio() == null || req.bio().isBlank() ? null : req.bio().trim();
        m.updateProfile(BirthYears.toFullYear(req.birthYear()), req.gender(), email,
                MemberDtos.joinGames(req.preferredGames()), bio, req.profilePublic());
        return MemberResponse.of(m);
    }

    /** 다른 회원 프로필 보기. 본인이 아니고 비공개면 선호 게임·기타 사항 숨김 */
    @Transactional(readOnly = true)
    public ProfileView profile(AuthMember viewer, Long id) {
        Member m = get(id);
        if (!m.isActive() && !viewer.isManager()) {
            throw ApiException.notFound("회원을 찾을 수 없습니다.");
        }
        boolean show = m.isProfilePublic() || viewer.id().equals(m.getId());
        return new ProfileView(m.getId(), m.displayName(), m.getBirthYear(), m.getGender(), m.getRole(),
                m.isProfilePublic(), show ? MemberDtos.splitGames(m.getPreferredGames()) : null,
                show ? m.getBio() : null,
                show ? memberGameRepository.findByMemberIdOrderByNameAsc(m.getId()).stream()
                        .map(com.ssb.scheduler.domain.game.MemberGame::getName).toList() : null);
    }

    /** (방장) 회원 이름 변경 */
    public void changeName(Long id, String name) {
        Member m = get(id);
        String trimmed = name.trim();
        if (!m.getName().equals(trimmed) && memberRepository.existsByName(trimmed)) {
            throw ApiException.conflict("이미 사용 중인 이름입니다. (예: 유진A, 유진B 처럼 구분)");
        }
        m.changeName(trimmed);
    }

    /** 회원 탈퇴 (방장은 불가) */
    public void withdraw(Long id, String password) {
        Member m = get(id);
        if (m.getRole() == Role.OWNER) {
            throw ApiException.badRequest("방장은 탈퇴할 수 없습니다. 방장을 다른 회원에게 넘긴 뒤 탈퇴해 주세요.");
        }
        if (!passwordEncoder.matches(password, m.getPasswordHash())) {
            throw ApiException.badRequest("비밀번호가 올바르지 않습니다.");
        }
        remove(m, FormerStatus.WITHDRAWN, null);
    }

    public void changePassword(Long id, PasswordChangeRequest req, String currentRefreshToken) {
        Member m = get(id);
        if (!passwordEncoder.matches(req.currentPassword(), m.getPasswordHash())) {
            throw ApiException.badRequest("현재 비밀번호가 올바르지 않습니다.");
        }
        Passwords.checkLength(req.newPassword());
        m.changePassword(passwordEncoder.encode(req.newPassword()));
        // 비밀번호를 바꾸면 다른 기기는 로그아웃 (비밀번호가 새어 나간 경우 대비)
        String keep = currentRefreshToken == null || currentRefreshToken.isBlank() ? "" : Hashes.sha256(currentRefreshToken);
        refreshTokenRepository.deleteAllByMemberIdExcept(id, keep);
    }

    /** 인원 명단 (활동 회원, 가나다순) */
    @Transactional(readOnly = true)
    public List<MemberListItem> list(AuthMember viewer) {
        Map<Long, LocalDate> lastDates = statsService.lastDates();
        Map<Long, Long> monthCounts = statsService.thisMonthCounts();
        return memberRepository.findByStatusOrderByNameAsc(MemberStatus.ACTIVE).stream()
                .sorted(Comparator.comparing(Member::getName, KOREAN))
                .map(m -> toItem(m, lastDates.get(m.getId()), monthCounts.getOrDefault(m.getId(), 0L), viewer))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MemberListItem> pending(AuthMember viewer) {
        return memberRepository.findByStatusOrderByCreatedAtAsc(MemberStatus.PENDING).stream()
                .map(m -> toItem(m, null, 0, viewer))
                .toList();
    }

    public void approve(Long id) {
        Member m = get(id);
        if (m.getStatus() != MemberStatus.PENDING) {
            throw ApiException.badRequest("승인 대기 중인 회원이 아닙니다.");
        }
        m.approve();
    }

    /** 가입 거절: 회원 테이블에서 삭제 → 이전 회원(가입 거절)으로 기록, 같은 이메일 재가입 불가 */
    public void reject(AuthMember manager, Long id) {
        Member m = get(id);
        if (m.getStatus() != MemberStatus.PENDING) {
            throw ApiException.badRequest("승인 대기 중인 회원이 아닙니다.");
        }
        remove(m, FormerStatus.REJECTED, manager.id());
    }

    /** 추방(강퇴): 앞으로의 일정 정리 → 회원 테이블에서 삭제 → 이전 회원(추방)으로 기록, 재가입 불가 */
    public void ban(AuthMember owner, Long id) {
        Member m = get(id);
        if (m.getId().equals(owner.id()) || m.getRole() == Role.OWNER) {
            throw ApiException.badRequest("방장은 추방할 수 없습니다.");
        }
        remove(m, FormerStatus.BANNED, owner.id());
    }

    /**
     * 회원 삭제 공통 처리.
     * 1) 앞으로의 참여 취소·주최한 앞으로의 벙 취소
     * 2) 이전 회원 테이블에 최소 정보(회원번호·이름·이메일·성별·출생연도·상태) 기록
     * 3) 회원 테이블에서 삭제 → 참여 기록·알림·로그인 토큰 등은 DB 가 함께 삭제,
     *    지난 벙의 주최자 칸은 빈칸('(탈퇴 회원)'으로 표시)
     */
    private void remove(Member m, FormerStatus status, Long byId) {
        Long id = m.getId();
        cancelUpcoming(id);
        formerMemberRepository.save(new FormerMember(m, status, byId));
        entityManager.flush();
        entityManager.clear(); // DB 에서 함께 지워질 값이 메모리에 남지 않게
        memberRepository.hardDelete(id);
    }

    /** 로그인 토큰 폐기 + 앞으로의 참여 취소 + 주최한 앞으로의 일정 취소 */
    private void cancelUpcoming(Long id) {
        refreshTokenRepository.deleteAllByMemberId(id);
        pushSubscriptionRepository.deleteAllByMemberId(id); // 더 이상 푸시 받지 않도록
        LocalDate today = Times.today();
        officialParticipationRepository.deleteUpcomingOf(id, today);
        for (MeetupParticipant p : meetupParticipantRepository.findUpcomingOf(id, today)) {
            if (p.getMeetup().isHost(id)) {
                p.getMeetup().changeStatus(MeetupStatus.CANCELED);
            } else {
                p.getMeetup().removeMemberAndGuests(id);
            }
        }
    }

    public void changeRole(AuthMember owner, Long id, Role role) {
        if (role == Role.OWNER) {
            throw ApiException.badRequest("방장 권한은 이 기능으로 넘길 수 없습니다.");
        }
        Member m = get(id);
        if (m.getId().equals(owner.id())) {
            throw ApiException.badRequest("본인 권한은 바꿀 수 없습니다.");
        }
        if (!m.isActive()) {
            throw ApiException.badRequest("활동 중인 회원만 권한을 바꿀 수 있습니다.");
        }
        m.changeRole(role);
    }

    private MemberListItem toItem(Member m, LocalDate lastDate, long monthCount, AuthMember viewer) {
        boolean self = viewer.id().equals(m.getId());
        String email = viewer.isOwner() || self ? m.getEmail() : null; // 이메일은 본인·방장만
        List<String> games = m.isProfilePublic() || self ? MemberDtos.splitGames(m.getPreferredGames()) : List.of();
        return new MemberListItem(m.getId(), m.getName(), m.getBirthYear(), m.getGender(),
                games, m.isProfilePublic(), m.getRole(), m.getStatus(), lastDate, monthCount,
                email, m.getCreatedAt());
    }
}
