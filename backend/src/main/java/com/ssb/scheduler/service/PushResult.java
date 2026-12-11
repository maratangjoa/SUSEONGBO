package com.ssb.scheduler.service;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * 마지막 푸시 발송 결과 (관리자 화면 '알림 보내기'에서 확인용, 서버 메모리에만 보관)
 * failCodes: 실패 응답 코드별 횟수 (예: 403 → 2, "오류" → 1), sample: 첫 실패 내용 일부
 */
public record PushResult(OffsetDateTime at, String title, int devices, int ok, int expired, int failed,
                         long millis, Map<String, Integer> failCodes, String sample) {
}
