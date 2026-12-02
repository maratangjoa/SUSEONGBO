package com.ssb.scheduler.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.ApiException;
import com.ssb.scheduler.domain.member.MemberRepository;
import com.ssb.scheduler.domain.notice.Notice;
import com.ssb.scheduler.domain.notice.NoticeCategory;
import com.ssb.scheduler.domain.notice.NoticeRepository;
import com.ssb.scheduler.web.dto.NoticeDtos.NoticeRequest;
import com.ssb.scheduler.web.dto.NoticeDtos.NoticeResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class NoticeService {

    private final NoticeRepository noticeRepository;
    private final MemberRepository memberRepository;

    @Transactional(readOnly = true)
    public List<NoticeResponse> list(NoticeCategory category) {
        return noticeRepository.findByCategoryOrderByPinnedDescCreatedAtDesc(category).stream()
                .map(NoticeResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public NoticeResponse get(Long id) {
        return NoticeResponse.of(find(id));
    }

    public NoticeResponse create(Long authorId, NoticeRequest req) {
        Notice notice = new Notice(req.category(), req.title().trim(), req.content(), req.pinned(),
                memberRepository.getReferenceById(authorId));
        return NoticeResponse.of(noticeRepository.save(notice));
    }

    public NoticeResponse update(Long id, NoticeRequest req) {
        Notice notice = find(id);
        notice.update(req.category(), req.title().trim(), req.content(), req.pinned());
        return NoticeResponse.of(notice);
    }

    public void delete(Long id) {
        noticeRepository.delete(find(id));
    }

    private Notice find(Long id) {
        return noticeRepository.findById(id).orElseThrow(() -> ApiException.notFound("공지를 찾을 수 없습니다."));
    }
}
