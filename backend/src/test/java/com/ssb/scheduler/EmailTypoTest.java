package com.ssb.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.ssb.scheduler.service.EmailTypo;

class EmailTypoTest {

    @Test
    @DisplayName("한 글자 오타는 고친 주소를 알려줌")
    void typos() {
        assertThat(EmailTypo.suggest("bu_0330@naver.ocm")).isEqualTo("bu_0330@naver.com");
        assertThat(EmailTypo.suggest("a@naver.co")).isEqualTo("a@naver.com");
        assertThat(EmailTypo.suggest("a@navercom")).isEqualTo("a@naver.com");
        assertThat(EmailTypo.suggest("A@Gmial.com")).isEqualTo("a@gmail.com");
        assertThat(EmailTypo.suggest("a@gmail.con")).isEqualTo("a@gmail.com");
        assertThat(EmailTypo.suggest("a@hanmail.ner")).isEqualTo("a@hanmail.net");
        assertThat(EmailTypo.suggest("a@daum.nte")).isEqualTo("a@daum.net");
    }

    @Test
    @DisplayName("맞는 주소·실제 있는 비슷한 도메인은 그대로")
    void valid() {
        assertThat(EmailTypo.suggest("a@naver.com")).isNull();
        assertThat(EmailTypo.suggest("a@nate.com")).isNull();
        assertThat(EmailTypo.suggest("a@mail.com")).isNull();
        assertThat(EmailTypo.suggest("a@ymail.com")).isNull();
        assertThat(EmailTypo.suggest("a@company.co.kr")).isNull();
        assertThat(EmailTypo.suggest("no-at-sign")).isNull();
    }

    @Test
    @DisplayName(".com / .net 으로 끝나는 주소만 허용")
    void allowedEnding() {
        assertThat(EmailTypo.hasAllowedEnding("a@naver.com")).isTrue();
        assertThat(EmailTypo.hasAllowedEnding("a@daum.net")).isTrue();
        assertThat(EmailTypo.hasAllowedEnding("A@Company.COM ")).isTrue();
        assertThat(EmailTypo.hasAllowedEnding("1@a.a")).isFalse();
        assertThat(EmailTypo.hasAllowedEnding("a@school.ac.kr")).isFalse();
        assertThat(EmailTypo.hasAllowedEnding("a@naver.co")).isFalse();
        assertThat(EmailTypo.hasAllowedEnding("a@.com")).isFalse();
        assertThat(EmailTypo.hasAllowedEnding("no-at.com")).isFalse();
    }
}
