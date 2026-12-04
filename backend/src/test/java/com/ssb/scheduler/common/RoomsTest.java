package com.ssb.scheduler.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RoomsTest {

    @Test
    void 여러_방_정리() {
        assertThat(Rooms.normalize("28,29,30")).isEqualTo("28,29,30");
        assertThat(Rooms.normalize("30, 28 29번")).isEqualTo("28,29,30");
        assertThat(Rooms.normalize("28번 방, 28")).isEqualTo("28");
        assertThat(Rooms.normalize("  ")).isNull();
        assertThat(Rooms.normalize(null)).isNull();
    }

    @Test
    void 숫자가_아니면_거절() {
        assertThatThrownBy(() -> Rooms.normalize("큰방")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> Rooms.normalize("1,2,3,4,5,6,7,8,9")).isInstanceOf(ApiException.class);
    }

    @Test
    void 화면_표시() {
        assertThat(Rooms.label("28,29,30")).isEqualTo("28·29·30번 방");
        assertThat(Rooms.label("21")).isEqualTo("21번 방");
        assertThat(Rooms.label(null)).isEqualTo("방 미정");
    }
}
