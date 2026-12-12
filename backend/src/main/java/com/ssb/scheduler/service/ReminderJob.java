package com.ssb.scheduler.service;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.ssb.scheduler.common.Rooms;
import com.ssb.scheduler.common.Times;
import com.ssb.scheduler.domain.meetup.Meetup;
import com.ssb.scheduler.domain.meetup.MeetupRepository;
import com.ssb.scheduler.domain.notification.NotificationType;
import com.ssb.scheduler.domain.official.OfficialParticipation;
import com.ssb.scheduler.domain.official.OfficialParticipationRepository;

import lombok.RequiredArgsConstructor;

/**
 * 시작 1시간 전 알림 (1분마다 확인)
 * - 벙: 시작 1시간 전 → 확정 참여자(게스트 제외)
 * - 공식일정: 내가 정한 시작 시간 1시간 전 → 본인
 * - 한 번 보내면 reminded_at 을 기록해 다시 보내지 않음 (벙 시간을 바꾸면 새 시간 기준으로 다시)
 * - 시작 1시간 안쪽에 만든 벙·참여는 방금 알고 있으니 보내지 않고 기록만
 */
@Component
@RequiredArgsConstructor
public class ReminderJob {

    private static final Logger log = LoggerFactory.getLogger(ReminderJob.class);
    static final long BEFORE_MINUTES = 60;

    private final MeetupRepository meetupRepository;
    private final OfficialParticipationRepository participationRepository;
    private final NotificationService notificationService;

    @Value("${app.reminder.auto:true}")
    private boolean auto;

    @Scheduled(initialDelay = 30_000, fixedDelay = 60_000)
    public void tick() {
        if (auto) {
            run(Times.now());
        }
    }

    /** now 기준으로 1시간 안에 시작하는 벙·공식일정 알림 (테스트에서도 사용) */
    @Transactional
    public int run(LocalDateTime now) {
        OffsetDateTime stamp = OffsetDateTime.now(Times.SEOUL);
        LocalDateTime until = now.plusMinutes(BEFORE_MINUTES);
        int sent = 0;

        for (Meetup m : meetupRepository.findReminderCandidates(now.toLocalDate(), until.toLocalDate())) {
            LocalDateTime start = m.startAt();
            if (!start.isAfter(now) || start.isAfter(until)) {
                continue; // 이미 시작했거나 아직 1시간 넘게 남음
            }
            m.markReminded(stamp);
            if (createdWithinWindow(m.getCreatedAt(), start)) {
                continue;
            }
            List<Long> members = m.getParticipants().stream()
                    .filter(p -> p.isConfirmed() && !p.isGuest())
                    .map(p -> p.getMember().getId())
                    .distinct()
                    .toList();
            if (!members.isEmpty()) {
                notificationService.notify(members, null, NotificationType.MEETUP_REMINDER,
                        "⏰ 1시간 뒤 벙이 시작해요",
                        "[" + m.getCategory().getLabel() + "] " + m.getTitle() + " · " + hhmm(start) + " · " + Rooms.label(m.getRoom()),
                        "/meetups/" + m.getId());
                sent += members.size();
            }
        }

        for (OfficialParticipation p : participationRepository.findReminderCandidates(now.toLocalDate(), until.toLocalDate())) {
            LocalDateTime start = LocalDateTime.of(p.getOfficialSchedule().getScheduleDate(), p.getStartTime());
            if (!start.isAfter(now) || start.isAfter(until)) {
                continue;
            }
            p.markReminded(stamp);
            if (createdWithinWindow(p.getCreatedAt(), start)) {
                continue;
            }
            notificationService.notifyOne(p.getMember().getId(), NotificationType.OFFICIAL_REMINDER,
                    "⏰ 1시간 뒤 공식일정이에요",
                    hhmm(start) + "부터 · " + Rooms.label(p.getOfficialSchedule().getRoom()),
                    "/calendar?date=" + p.getOfficialSchedule().getScheduleDate());
            sent++;
        }
        if (sent > 0) {
            log.info("1시간 전 알림 {}명", sent);
        }
        return sent;
    }

    /** 시작 1시간 안쪽에 만들었으면 true (방금 만든 사람에게 또 알릴 필요 없음) */
    private static boolean createdWithinWindow(OffsetDateTime createdAt, LocalDateTime start) {
        if (createdAt == null) {
            return false;
        }
        LocalDateTime created = createdAt.atZoneSameInstant(Times.SEOUL).toLocalDateTime();
        return created.isAfter(start.minusMinutes(BEFORE_MINUTES));
    }

    private static String hhmm(LocalDateTime t) {
        return Times.hhmm(t);
    }
}
