package com.ssb.scheduler.common;

import java.time.LocalDate;
import java.time.ZoneId;

public final class Times {

    public static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private Times() {
    }

    public static LocalDate today() {
        return LocalDate.now(SEOUL);
    }
}
