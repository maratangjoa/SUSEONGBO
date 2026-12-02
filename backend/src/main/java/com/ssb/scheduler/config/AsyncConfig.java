package com.ssb.scheduler.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** 푸시 발송을 요청 처리와 분리해 백그라운드로 보내기 위함 */
@Configuration
@EnableAsync
public class AsyncConfig {
}
