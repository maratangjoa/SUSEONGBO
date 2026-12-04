package com.ssb.scheduler.common;

import java.util.Arrays;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * 방 번호. 여러 방을 함께 쓸 수 있음 (예: "28, 29, 30번" → 저장 "28,29,30").
 * 숫자만 받는다: 화면·알림에서 "28·29·30번 방"처럼 같은 모양으로 보여주기 위해.
 */
public final class Rooms {

    public static final int MAX_ROOMS = 8;

    private Rooms() {
    }

    /** 입력 정리: 비어 있으면 null(방 미정), 쉼표·띄어쓰기·'번'·'방' 허용, 중복 제거 후 작은 번호부터 */
    public static String normalize(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String cleaned = input.replaceAll("[번방호]", " ");
        String[] parts = cleaned.split("[\\s,·/.、~-]+");
        TreeSet<Integer> rooms = new TreeSet<>();
        for (String p : parts) {
            if (p.isBlank()) {
                continue;
            }
            if (!p.matches("\\d{1,3}")) {
                throw ApiException.badRequest("방 번호는 숫자로 입력해 주세요. (예: 28, 29, 30)");
            }
            int n = Integer.parseInt(p);
            if (n < 1) {
                throw ApiException.badRequest("방 번호는 1 이상입니다.");
            }
            rooms.add(n);
        }
        if (rooms.isEmpty()) {
            return null;
        }
        if (rooms.size() > MAX_ROOMS) {
            throw ApiException.badRequest("방은 최대 " + MAX_ROOMS + "개까지 등록할 수 있어요.");
        }
        return rooms.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    /** "28,29,30" → "28·29·30번 방", null → "방 미정" (예전 글자 값은 그대로) */
    public static String label(String room) {
        if (room == null || room.isBlank()) {
            return "방 미정";
        }
        if (!room.matches("[\\d,]+")) {
            return room;
        }
        return Arrays.stream(room.split(",")).collect(Collectors.joining("·")) + "번 방";
    }
}
