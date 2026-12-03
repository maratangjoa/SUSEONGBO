package com.ssb.scheduler.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.ssb.scheduler.security.AuthMember;
import com.ssb.scheduler.service.NotificationService;
import com.ssb.scheduler.service.PushSender;
import com.ssb.scheduler.service.PushSubscriptionService;
import com.ssb.scheduler.web.dto.NotificationDtos.NotificationItem;
import com.ssb.scheduler.web.dto.NotificationDtos.PushConfig;
import com.ssb.scheduler.web.dto.NotificationDtos.SettingItem;
import com.ssb.scheduler.web.dto.NotificationDtos.SettingRequest;
import com.ssb.scheduler.web.dto.NotificationDtos.SubscribeRequest;
import com.ssb.scheduler.web.dto.NotificationDtos.UnreadCount;
import com.ssb.scheduler.web.dto.NotificationDtos.UnsubscribeRequest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final PushSubscriptionService subscriptionService;
    private final PushSender pushSender;

    @GetMapping("/notifications")
    public List<NotificationItem> list(@AuthenticationPrincipal AuthMember me) {
        return notificationService.list(me.id());
    }

    @GetMapping("/notifications/unread-count")
    public UnreadCount unread(@AuthenticationPrincipal AuthMember me) {
        return new UnreadCount(notificationService.unreadCount(me.id()));
    }

    @PatchMapping("/notifications/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@AuthenticationPrincipal AuthMember me, @PathVariable Long id) {
        notificationService.markRead(me.id(), id);
    }

    @PatchMapping("/notifications/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void readAll(@AuthenticationPrincipal AuthMember me) {
        notificationService.markAllRead(me.id());
    }

    /** 알림 종류별 on/off */
    @GetMapping("/notifications/settings")
    public List<SettingItem> settings(@AuthenticationPrincipal AuthMember me) {
        return notificationService.settings(me.id());
    }

    @PutMapping("/notifications/settings")
    public List<SettingItem> changeSetting(@AuthenticationPrincipal AuthMember me,
                                           @Valid @RequestBody SettingRequest req) {
        return notificationService.changeSetting(me.id(), req.type(), req.enabled());
    }

    /** 푸시 사용 가능 여부와 공개키(브라우저 구독에 필요) */
    @GetMapping("/push/config")
    public PushConfig config(@AuthenticationPrincipal AuthMember me) {
        return new PushConfig(pushSender.isEnabled(), pushSender.getPublicKey(), subscriptionService.countDevices(me.id()));
    }

    @PostMapping("/push/subscribe")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void subscribe(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody SubscribeRequest req,
                          @RequestHeader(value = "User-Agent", required = false) String userAgent) {
        subscriptionService.subscribe(me.id(), req, userAgent);
    }

    @DeleteMapping("/push/subscribe")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unsubscribe(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody UnsubscribeRequest req) {
        subscriptionService.unsubscribe(me.id(), req.endpoint());
    }
}
