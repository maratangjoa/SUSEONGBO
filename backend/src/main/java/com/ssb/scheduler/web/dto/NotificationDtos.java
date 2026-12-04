package com.ssb.scheduler.web.dto;

import java.time.OffsetDateTime;

import com.ssb.scheduler.domain.notification.AppNotification;
import com.ssb.scheduler.domain.notification.NotificationType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotificationItem(Long id, NotificationType type, String title, String body, String link,
                                   boolean read, OffsetDateTime createdAt) {

        public static NotificationItem of(AppNotification n) {
            return new NotificationItem(n.getId(), n.getType(), n.getTitle(), n.getBody(), n.getLink(),
                    n.getReadAt() != null, n.getCreatedAt());
        }
    }

    public record UnreadCount(long count) {
    }

    public record SettingItem(NotificationType type, boolean enabled) {
    }

    public record SettingRequest(@NotNull NotificationType type, @NotNull Boolean enabled) {
    }

    public record PushConfig(boolean enabled, String publicKey, long myDevices) {
    }

    public record SubscribeKeys(@NotBlank @Size(max = 200) String p256dh, @NotBlank @Size(max = 100) String auth) {
    }

    public record SubscribeRequest(@NotBlank @Size(max = 500) String endpoint, @NotNull @Valid SubscribeKeys keys) {
    }

    public record UnsubscribeRequest(@NotBlank @Size(max = 500) String endpoint) {
    }

    public record BroadcastRequest(
            @NotBlank(message = "제목을 입력해 주세요.") @Size(max = 100) String title,
            @Size(max = 300) String body,
            /** 앱 안 주소만 허용 (외부 사이트로 보내는 피싱 방지) */
            @Size(max = 200) @Pattern(regexp = "^$|^/(?![/\\\\])[^\\s]*$", message = "링크는 /로 시작하는 앱 안 주소만 쓸 수 있어요.") String link) {
    }
}
