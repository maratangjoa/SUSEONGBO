package com.ssb.scheduler.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 푸시 발송을 요청 처리와 분리해 백그라운드로 보내기 위함 + 주기 작업(만료 토큰 정리 등) */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {
}
