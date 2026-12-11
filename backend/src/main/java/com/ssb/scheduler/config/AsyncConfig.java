package com.ssb.scheduler.config;

import java.util.concurrent.Executor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/** 푸시 발송을 요청 처리와 분리해 백그라운드로 보내기 위함 + 주기 작업(만료 토큰 정리 등) */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {

    /**
     * 푸시 전용 스레드 1개: 전체 알림도 기기별로 차례차례 보내서
     * 소형 서버(1 vCPU)에서 사이트 응답을 방해하지 않게 함. (대기열 200건, 모임 규모엔 넉넉함)
     */
    @Bean(name = "pushExecutor")
    public Executor pushExecutor() {
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setCorePoolSize(1);
        ex.setMaxPoolSize(1);
        ex.setQueueCapacity(200);
        ex.setThreadNamePrefix("push-");
        ex.setThreadPriority(Thread.MIN_PRIORITY);
        ex.initialize();
        return ex;
    }
}
