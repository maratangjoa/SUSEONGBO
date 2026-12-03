package com.ssb.scheduler.security;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ssb.scheduler.common.ApiException;

/**
 * 간단한 요청 횟수 제한 (서버 1대 기준, 메모리 저장).
 * 로그인 비밀번호 맞히기, 인증코드 메일 폭탄, 회원 정보 캐내기를 막는다.
 * 서버를 여러 대로 늘리면 Redis 같은 공용 저장소로 바꿔야 한다.
 */
@Component
public class RateLimiter {

    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final Clock clock;

    public RateLimiter() {
        this(Clock.systemUTC());
    }

    RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** window 안에 max 번을 넘으면 429 오류. 넘지 않으면 이번 요청을 기록 */
    public void check(String key, int max, Duration window, String message) {
        long now = clock.millis();
        long from = now - window.toMillis();
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst() < from) {
                q.pollFirst();
            }
            if (q.size() >= max) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS", message);
            }
            q.addLast(now);
        }
    }

    /** 기록만 남김 (예: 로그인 실패) */
    public void record(String key) {
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            q.addLast(clock.millis());
        }
    }

    /** 기록 없이 횟수만 확인 */
    public void ensureBelow(String key, int max, Duration window, String message) {
        Deque<Long> q = hits.get(key);
        if (q == null) {
            return;
        }
        long from = clock.millis() - window.toMillis();
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst() < from) {
                q.pollFirst();
            }
            if (q.size() >= max) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS", message);
            }
        }
    }

    public void reset(String key) {
        hits.remove(key);
    }

    /** 테스트용: 모든 기록 삭제 */
    public void clearAll() {
        hits.clear();
    }

    /** 오래된 기록 정리 (메모리 누수 방지) */
    @Scheduled(fixedDelay = 600_000)
    public void cleanup() {
        long from = clock.millis() - Duration.ofHours(2).toMillis();
        hits.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                return e.getValue().isEmpty() || e.getValue().peekLast() < from;
            }
        });
    }
}
