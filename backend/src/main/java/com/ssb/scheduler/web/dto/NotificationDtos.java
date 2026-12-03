package com.ssb.scheduler.web.dto;

import java.time.OffsetDateTime;

import com.ssb.scheduler.domain.notification.AppNotification;
import com.ssb.scheduler.domain.notification.NotificationType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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

    public record SubscribeKeys(@NotBlank String p256dh, @NotBlank String auth) {
    }

    public record SubscribeRequest(@NotBlank @Size(max = 500) String endpoint, @NotNull @Valid SubscribeKeys keys) {
    }

    public record UnsubscribeRequest(@NotBlank String endpoint) {
    }

    public record BroadcastRequest(
            @NotBlank(message = "제목을 입력해 주세요.") @Size(max = 100) String title,
            @Size(max = 300) String body,
            @Size(max = 200) String link) {
    }
}
