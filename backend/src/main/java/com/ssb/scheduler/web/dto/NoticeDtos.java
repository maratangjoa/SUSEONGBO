package com.ssb.scheduler.web.dto;

import java.time.OffsetDateTime;

import com.ssb.scheduler.domain.notice.Notice;
import com.ssb.scheduler.domain.notice.NoticeCategory;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class NoticeDtos {

    private NoticeDtos() {
    }

    public record NoticeRequest(
            @NotNull(message = "분류를 선택해 주세요.") NoticeCategory category,
            @NotBlank(message = "제목을 입력해 주세요.") @Size(max = 40, message = "공지 제목은 40자 이하입니다.") String title,
            @NotBlank(message = "내용을 입력해 주세요.") @Size(max = 5000, message = "내용은 5000자 이내입니다.") String content,
            boolean pinned) {
    }

    public record NoticeResponse(Long id, NoticeCategory category, String title, String content, boolean pinned,
                                 String authorName, OffsetDateTime createdAt, OffsetDateTime updatedAt) {

        public static NoticeResponse of(Notice n) {
            return new NoticeResponse(n.getId(), n.getCategory(), n.getTitle(), n.getContent(), n.isPinned(),
                    n.getAuthor() == null ? "(알 수 없음)" : n.getAuthor().getName(),
                    n.getCreatedAt(), n.getUpdatedAt());
        }
    }
}
