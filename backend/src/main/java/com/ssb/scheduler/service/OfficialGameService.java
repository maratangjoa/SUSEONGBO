package com.ssb.scheduler.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.member.Member;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.official.OfficialBringGame;
import com.ssb.scheduler.domain.official.OfficialBringGameRepository;
import com.ssb.scheduler.domain.official.OfficialParticipationRepository;
import com.ssb.scheduler.domain.official.OfficialSchedule;
import com.ssb.scheduler.domain.official.OfficialScheduleRepository;
import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.web.dto.ScheduleDtos.BringGameItem;
import com.ssb.scheduler.web.dto.ScheduleDtos.BringGamesResponse;
import com.ssb.scheduler.web.dto.ScheduleDtos.BringerDto;

import lombok.RequiredArgsConstructor;

/**
 * 공식일정 '오늘 가져올 게임'.
 * - 그날 공식일정에 참여 중인 회원만 적을 수 있음 (지난 날짜는 못 바꿈)
 * - 한 사람 5개까지, 같은 이름(대소문자·앞뒤 공백 무시)은 하나로
 * - 알림은 보내지 않음 (모아보기로만 확인)
 */
@Service
@RequiredArgsConstructor
@Transactional
public class OfficialGameService {

    public static final int MAX_GAMES = 5;

    private final OfficialScheduleRepository scheduleRepository;
    private final OfficialParticipationRepository participationRepository;
    private final OfficialBringGameRepository bringGameRepository;
    private final MemberRepository memberRepository;

    @Transactional(readOnly = true)
    public BringGamesResponse games(LocalDate date, AuthMember viewer) {
        OfficialSchedule s = scheduleRepository.findByScheduleDate(date).orElse(null);
        if (s == null) {
            return new BringGamesResponse(List.of(), List.of(), false, viewer.isManager());
        }
        return toResponse(s, date, viewer);
    }

    public BringGamesResponse saveMine(LocalDate date, AuthMember viewer, List<String> games) {
        Long memberId = viewer.id();
        if (date.isBefore(Times.today())) {
            throw ApiException.badRequest("지난 날짜는 바꿀 수 없어요.");
        }
        OfficialSchedule s = scheduleRepository.findByScheduleDate(date)
                .orElseThrow(() -> ApiException.badRequest("이 날 공식일정에 먼저 참여해 주세요."));
        if (!participates(s, memberId)) {
            throw ApiException.badRequest("이 날 공식일정에 먼저 참여해 주세요.");
        }
        // 앞뒤 공백 제거 + 같은 이름(대소문자 무시) 하나로
        Map<String, String> unique = new LinkedHashMap<>();
        for (String g : games) {
            String name = g == null ? "" : g.trim();
            if (!name.isEmpty()) {
                unique.putIfAbsent(name.toLowerCase(Locale.ROOT), name);
            }
        }
        if (unique.size() > MAX_GAMES) {
            throw ApiException.badRequest("가져올 게임은 5개까지 적을 수 있어요.");
        }
        Member me = memberRepository.getReferenceById(memberId);
        bringGameRepository.deleteMine(s.getId(), memberId);
        for (String name : unique.values()) {
            bringGameRepository.save(new OfficialBringGame(s, me, name));
        }
        bringGameRepository.flush();
        return toResponse(s, date, viewer);
    }

    /**
     * 방장·부방장: 부적절한 게임 이름 삭제 (그 이름으로 적은 사람 모두에게서 지움, 지난 날짜도 가능)
     * 이름은 대소문자·앞뒤 공백 무시
     */
    public BringGamesResponse removeByManager(LocalDate date, AuthMember viewer, String name) {
        if (!viewer.isManager()) {
            throw ApiException.forbidden("방장·부방장만 지울 수 있어요.");
        }
        OfficialSchedule s = scheduleRepository.findByScheduleDate(date)
                .orElseThrow(() -> ApiException.notFound("이 날 공식일정이 없어요."));
        String key = name == null ? "" : name.trim();
        if (bringGameRepository.deleteByName(s.getId(), key) == 0) {
            throw ApiException.notFound("이미 지워졌거나 없는 게임이에요.");
        }
        return toResponse(s, date, viewer);
    }

    /** 공식일정 참여를 취소하면 가져올 게임도 지움 (OfficialService 에서 부름) */
    public void clearMine(OfficialSchedule s, Long memberId) {
        bringGameRepository.deleteMine(s.getId(), memberId);
    }

    private boolean participates(OfficialSchedule s, Long memberId) {
        return participationRepository.findAllWithMember(s.getId()).stream()
                .anyMatch(p -> !p.isGuest() && p.getMember().getId().equals(memberId));
    }

    private BringGamesResponse toResponse(OfficialSchedule s, LocalDate date, AuthMember viewer) {
        Long viewerId = viewer.id();
        Map<String, String> names = new LinkedHashMap<>();       // 소문자 키 → 처음 적힌 이름
        Map<String, List<BringerDto>> bringers = new LinkedHashMap<>();
        List<String> mine = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        for (OfficialBringGame g : bringGameRepository.findAllWithMember(s.getId())) {
            String key = g.getName().toLowerCase(Locale.ROOT);
            names.putIfAbsent(key, g.getName());
            Member m = g.getMember();
            bringers.computeIfAbsent(key, k -> new ArrayList<>()).add(new BringerDto(m.getId(), m.getName(),
                    m.getBirthYear() == null ? null : m.getBirthYear().intValue(), m.getGender()));
            if (m.getId().equals(viewerId)) {
                mine.add(g.getName());
            }
            seen.add(m.getId());
        }
        List<BringGameItem> items = new ArrayList<>();
        names.forEach((key, name) -> items.add(new BringGameItem(name, bringers.get(key))));
        // 여러 명이 가져오는 게임 먼저, 그다음 이름순
        items.sort((a, b) -> b.bringers().size() != a.bringers().size()
                ? b.bringers().size() - a.bringers().size() : a.name().compareTo(b.name()));
        boolean canEdit = !date.isBefore(Times.today()) && participates(s, viewerId);
        return new BringGamesResponse(items, mine, canEdit, viewer.isManager());
    }
}
