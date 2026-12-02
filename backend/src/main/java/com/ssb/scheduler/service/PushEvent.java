package com.ssb.scheduler.service;

import java.util.List;

/** DB 저장(커밋)이 끝난 뒤 푸시를 보내기 위한 이벤트 */
public record PushEvent(List<Long> memberIds, String title, String body, String link) {
}
