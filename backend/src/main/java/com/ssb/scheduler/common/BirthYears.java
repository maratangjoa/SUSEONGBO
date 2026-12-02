package com.ssb.scheduler.common;


/** 화면은 출생연도 뒤 2자리(예: 98)로 입력 → 저장은 4자리(1998) */
public final class BirthYears {

    private BirthYears() {
    }

    /** 98 → 1998, 02 → 2002. 올해 뒤 2자리보다 크면 1900년대로 본다. 4자리가 오면 그대로 */
    public static short toFullYear(Integer value) {
        if (value == null) {
            throw ApiException.badRequest("출생연도 뒤 2자리를 입력해 주세요.");
        }
        if (value >= 1900) {
            return value.shortValue();
        }
        if (value < 0 || value > 99) {
            throw ApiException.badRequest("출생연도 뒤 2자리를 입력해 주세요. (예: 98)");
        }
        int current = Times.today().getYear() % 100;
        return (short) (value > current ? 1900 + value : 2000 + value);
    }

    public static Short toFullYearOrNull(Integer value) {
        return value == null ? null : toFullYear(value);
    }
}
