package com.ssb.scheduler.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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

import com.ssb.scheduler.domain.notice.NoticeCategory;
import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.service.NoticeService;
import com.ssb.scheduler.web.dto.NoticeDtos.NoticeRequest;
import com.ssb.scheduler.web.dto.NoticeDtos.NoticeResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/notices")
@RequiredArgsConstructor
public class NoticeController {

    private final NoticeService noticeService;

    @GetMapping
    public List<NoticeResponse> list(@RequestParam(defaultValue = "NOTICE") NoticeCategory category) {
        return noticeService.list(category);
    }

    @GetMapping("/{id}")
    public NoticeResponse get(@PathVariable Long id) {
        return noticeService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public NoticeResponse create(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody NoticeRequest req) {
        return noticeService.create(me.id(), req);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public NoticeResponse update(@PathVariable Long id, @Valid @RequestBody NoticeRequest req) {
        return noticeService.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public void delete(@PathVariable Long id) {
        noticeService.delete(id);
    }
}
