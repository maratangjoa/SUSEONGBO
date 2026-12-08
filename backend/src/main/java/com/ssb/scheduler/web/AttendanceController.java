package com.ssb.scheduler.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.ssb.scheduler.domain.attendance.AttendanceSource;
import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.service.AttendanceService;
import com.ssb.scheduler.service.GameService;
import com.ssb.scheduler.web.dto.AttendanceDtos.AttendanceContext;
import com.ssb.scheduler.web.dto.AttendanceDtos.AttendanceItem;
import com.ssb.scheduler.web.dto.AttendanceDtos.GamesRequest;
import com.ssb.scheduler.web.dto.AttendanceDtos.NoshowRequest;
import com.ssb.scheduler.web.dto.AttendanceDtos.NoteItem;
import com.ssb.scheduler.web.dto.AttendanceDtos.NoteRequest;
import com.ssb.scheduler.web.dto.AuthDtos.MessageResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 출석·노쇼 신고, 보유 게임, 게임 메모 (로그인한 회원) */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AttendanceController {

    private final AttendanceService attendanceService;
    private final GameService gameService;

    /** 일정 화면용: type=MEETUP&ref=벙id 또는 type=OFFICIAL&ref=YYYY-MM-DD */
    @GetMapping("/attendances/context")
    public AttendanceContext context(@AuthenticationPrincipal AuthMember me, @RequestParam AttendanceSource type,
                                     @RequestParam String ref) {
        return attendanceService.context(me, type, ref);
    }

    @PostMapping("/attendances/noshow")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse report(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody NoshowRequest req) {
        attendanceService.report(me, req.type(), req.ref(), req.memberId(), req.reason());
        return new MessageResponse("신고했어요. 방장·부방장이 확인 후 처리합니다.");
    }

    @GetMapping("/me/attendances")
    public List<AttendanceItem> myAttendances(@AuthenticationPrincipal AuthMember me) {
        return attendanceService.mine(me.id());
    }

    // ---------- 보유 게임 ----------

    @GetMapping("/me/games")
    public List<String> myGames(@AuthenticationPrincipal AuthMember me) {
        return gameService.games(me.id());
    }

    @PutMapping("/me/games")
    public List<String> replaceGames(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody GamesRequest req) {
        return gameService.replaceGames(me.id(), req.games());
    }

    // ---------- 게임 메모 ----------

    @GetMapping("/me/notes")
    public List<NoteItem> notes(@AuthenticationPrincipal AuthMember me) {
        return gameService.notes(me.id());
    }

    @PostMapping("/me/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public NoteItem createNote(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody NoteRequest req) {
        return gameService.create(me.id(), req);
    }

    @PutMapping("/me/notes/{id}")
    public NoteItem updateNote(@AuthenticationPrincipal AuthMember me, @PathVariable Long id,
                               @Valid @RequestBody NoteRequest req) {
        return gameService.update(me.id(), id, req);
    }

    @DeleteMapping("/me/notes/{id}")
    public MessageResponse deleteNote(@AuthenticationPrincipal AuthMember me, @PathVariable Long id) {
        gameService.delete(me.id(), id);
        return new MessageResponse("메모를 지웠어요.");
    }
}
