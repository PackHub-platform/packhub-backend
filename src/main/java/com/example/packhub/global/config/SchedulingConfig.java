package com.example.packhub.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** @Scheduled 작업을 켠다 (결제 결과 재확인: PaymentReconcileScheduler) */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
