package com.ssb.scheduler.common;

/**
 * 방 번호: 한 개만, 수성보 방 범위(20~33번) 안에서.
 * 숫자만 저장하고 화면·알림에서는 "28번 방"처럼 보여준다.
 */
public final class Rooms {

    public static final int MIN = 20;
    public static final int MAX = 33;

    private Rooms() {
    }

    /** 입력 정리: 비어 있으면 null(방 미정). "28", "28번", "28번 방" 허용 */
    public static String normalize(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String n = input.replaceAll("[번방호\\s]", "");
        if (!n.matches("\\d{1,3}")) {
            throw ApiException.badRequest("방 번호는 숫자 하나만 입력해 주세요. (" + MIN + "~" + MAX + "번)");
        }
        int room = Integer.parseInt(n);
        if (room < MIN || room > MAX) {
            throw ApiException.badRequest("방 번호는 " + MIN + "~" + MAX + "번 사이로 입력해 주세요.");
        }
        return String.valueOf(room);
    }

    /** "28" → "28번 방", null → "방 미정" (예전 값은 그대로) */
    public static String label(String room) {
        if (room == null || room.isBlank()) {
            return "방 미정";
        }
        return room.matches("\\d+") ? room + "번 방" : room;
    }
}
