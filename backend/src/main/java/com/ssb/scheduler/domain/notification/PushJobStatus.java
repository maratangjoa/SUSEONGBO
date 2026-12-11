package com.ssb.scheduler.domain.notification;

/** 푸시 발송 작업 상태 */
public enum PushJobStatus {
    PENDING,     // 보낼 차례 기다림 (처음 또는 재시도 대기)
    PROCESSING,  // 일꾼이 보내는 중
    SUCCESS,     // 푸시 서버가 받음
    FAIL,        // 실패 (재시도 끝, 재시도 안 되는 오류, 벙 시작 2시간 전이라 재시도 중단)
    SKIPPED,     // 보낼 필요 없음 (사라진·취소·완료된 벙, 기기 알림 해제)
    EXPIRED      // 기기 구독 만료(404·410) → 구독도 삭제
}
