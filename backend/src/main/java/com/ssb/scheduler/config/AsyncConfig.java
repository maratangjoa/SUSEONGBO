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
     * 푸시 보내는 일꾼 2명: 발송은 대부분 상대 서버 응답을 기다리는 시간이라
     * 2명이면 CPU 1개 서버에서도 사이트 응답을 방해하지 않고 속도는 2배.
     * (발송 작업 자체는 DB push_jobs 에 있으므로 이 대기열은 한 번에 꺼낸 20건만 담음)
     */
    @Bean(name = "pushExecutor")
    public Executor pushExecutor() {
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setCorePoolSize(2);
        ex.setMaxPoolSize(2);
        ex.setQueueCapacity(100);
        ex.setThreadNamePrefix("push-");
        ex.initialize();
        return ex;
    }

    /** 알림 저장 직후 푸시 일꾼을 깨우는 스레드 1개 (요청 처리 스레드를 붙잡지 않게) */
    @Bean(name = "pushDispatcher")
    public Executor pushDispatcher() {
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setCorePoolSize(1);
        ex.setMaxPoolSize(1);
        ex.setQueueCapacity(10);
        ex.setThreadNamePrefix("push-dispatch-");
        ex.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.DiscardPolicy()); // 이미 깨어 있으면 버려도 됨
        ex.initialize();
        return ex;
    }
}
