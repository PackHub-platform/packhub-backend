package com.example.packhub.global.config;

import org.springframework.boot.task.ThreadPoolTaskSchedulerBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/** @Scheduled 작업을 켠다 (결제 결과 재확인: PaymentReconcileScheduler) */
@Configuration
@EnableScheduling
public class SchedulingConfig {

	/**
	 * @Scheduled 작업이 쓰는 스케줄러. Spring Boot 기본값(스레드 1개)과 같다.
	 * 웹소켓을 켜면 웹소켓용 스케줄러(스레드 여러 개)가 생겨 Boot가 기본 스케줄러를 만들지 않는다.
	 * 그러면 결제 작업들이 웹소켓용 스케줄러에서 동시에 돌 수 있어 직접 만든다. 이름이 taskScheduler여야 @Scheduled가 고른다.
	 */
	@Bean
	public ThreadPoolTaskScheduler taskScheduler(ThreadPoolTaskSchedulerBuilder builder) {
		return builder.build();
	}
}
