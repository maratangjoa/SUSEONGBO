package com.ssb.scheduler;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SsbSchedulerApplication {

    public static void main(String[] args) {
        // 모든 날짜/시간을 한국 시간 기준으로 처리
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
        SpringApplication.run(SsbSchedulerApplication.class, args);
    }
}
