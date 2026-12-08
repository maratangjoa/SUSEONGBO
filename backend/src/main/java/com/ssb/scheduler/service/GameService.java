package com.ssb.scheduler.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.domain.game.GameNote;
import com.ssb.scheduler.domain.game.GameNoteRepository;
import com.ssb.scheduler.domain.game.MemberGame;
import com.ssb.scheduler.domain.game.MemberGameRepository;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.web.dto.AttendanceDtos.NoteItem;
import com.ssb.scheduler.web.dto.AttendanceDtos.NoteRequest;

import lombok.RequiredArgsConstructor;

/** 보유 보드게임(프로필 공개)·게임 메모(본인만) */
@Service
@RequiredArgsConstructor
@Transactional
public class GameService {

    private static final int MAX_NOTES = 500;

    private final MemberGameRepository gameRepository;
    private final GameNoteRepository noteRepository;
    private final MemberRepository memberRepository;

    @Transactional(readOnly = true)
    public List<String> games(Long memberId) {
        return gameRepository.findByMemberIdOrderByNameAsc(memberId).stream().map(MemberGame::getName).toList();
    }

    /** 보유 게임 목록 통째로 바꾸기 (대소문자·앞뒤 공백 무시하고 중복 제거) */
    public List<String> replaceGames(Long memberId, List<String> names) {
        Map<String, String> unique = new LinkedHashMap<>();
        for (String n : names) {
            String t = n.trim().replaceAll("\\s+", " ");
            if (!t.isEmpty()) {
                unique.putIfAbsent(t.toLowerCase(Locale.ROOT), t);
            }
        }
        gameRepository.deleteAllOf(memberId);
        var member = memberRepository.getReferenceById(memberId);
        gameRepository.saveAll(unique.values().stream().map(n -> new MemberGame(member, n)).toList());
        return games(memberId);
    }

    @Transactional(readOnly = true)
    public List<NoteItem> notes(Long memberId) {
        return noteRepository.findByMemberIdOrderByPlayedOnDescUpdatedAtDesc(memberId).stream()
                .map(GameService::toItem).toList();
    }

    public NoteItem create(Long memberId, NoteRequest req) {
        if (noteRepository.countByMemberId(memberId) >= MAX_NOTES) {
            throw ApiException.badRequest("메모는 " + MAX_NOTES + "개까지 만들 수 있어요. 오래된 메모를 정리해 주세요.");
        }
        GameNote n = noteRepository.save(new GameNote(memberRepository.getReferenceById(memberId),
                req.title().trim(), blankToNull(req.content()), req.playedOn()));
        return toItem(n);
    }

    public NoteItem update(Long memberId, Long id, NoteRequest req) {
        GameNote n = noteRepository.findByIdAndMemberId(id, memberId)
                .orElseThrow(() -> ApiException.notFound("메모를 찾을 수 없습니다."));
        n.update(req.title().trim(), blankToNull(req.content()), req.playedOn());
        noteRepository.flush();
        return toItem(n);
    }

    public void delete(Long memberId, Long id) {
        GameNote n = noteRepository.findByIdAndMemberId(id, memberId)
                .orElseThrow(() -> ApiException.notFound("메모를 찾을 수 없습니다."));
        noteRepository.delete(n);
    }

    private static NoteItem toItem(GameNote n) {
        return new NoteItem(n.getId(), n.getTitle(), n.getContent(), n.getPlayedOn(), n.getMeetupId(), n.getUpdatedAt());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
