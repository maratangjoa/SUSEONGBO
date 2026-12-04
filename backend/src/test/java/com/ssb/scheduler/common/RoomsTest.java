package com.ssb.scheduler.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RoomsTest {

    @Test
    void 방_하나_정리() {
        assertThat(Rooms.normalize("28")).isEqualTo("28");
        assertThat(Rooms.normalize(" 28번 방 ")).isEqualTo("28");
        assertThat(Rooms.normalize("20")).isEqualTo("20");
        assertThat(Rooms.normalize("33")).isEqualTo("33");
        assertThat(Rooms.normalize("  ")).isNull();
        assertThat(Rooms.normalize(null)).isNull();
    }

    @Test
    void 범위_밖이거나_여러_개면_거절() {
        for (String bad : new String[] {"19", "34", "3", "28,29", "28 29", "큰방", "1000"}) {
            assertThatThrownBy(() -> Rooms.normalize(bad)).as(bad).isInstanceOf(ApiException.class);
        }
    }

    @Test
    void 화면_표시() {
        assertThat(Rooms.label("28")).isEqualTo("28번 방");
        assertThat(Rooms.label(null)).isEqualTo("방 미정");
    }
}
