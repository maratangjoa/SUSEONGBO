package com.ssb.scheduler.common;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.ZoneId;

public final class Times {

    public static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private Times() {
    }

    public static LocalDate today() {
        return LocalDate.now(SEOUL);
    }

    /** 지금 한국 시각 (분 단위) */
    public static LocalDateTime now() {
        return LocalDateTime.now(SEOUL).truncatedTo(ChronoUnit.MINUTES);
    }

    /** 안내 문구용 'HH:mm' */
    public static String hhmm(LocalDateTime t) {
        return t.format(DateTimeFormatter.ofPattern("HH:mm"));
    }
}
