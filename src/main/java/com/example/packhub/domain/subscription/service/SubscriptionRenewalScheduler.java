package com.example.packhub.domain.subscription.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 매일 오전 10시(한국 시간)에 이용권을 만료하고 정기결제한다 (11-10).
 * 10시인 이유: 서버 시간대가 UTC여도 한국 날짜와 같은 날짜가 되는 시각이다 (서버 코드는 LocalDate.now()로 오늘을 정한다).
 * 서버가 꺼져 하루를 건너뛰어도 다음 날 결제일이 지난 이용권까지 처리한다.
 * 서버가 한 대라 분산 잠금은 없다. 같은 이용권은 회원 행 잠금과 "오늘 이미 시도했는지" 검사로 한 번만 결제한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SubscriptionRenewalScheduler {

	private final SubscriptionService subscriptionService;

	@Scheduled(cron = "0 0 10 * * *", zone = "Asia/Seoul")
	public void run() {
		// 만료 단계에서 대상 조회가 실패해도 정기결제는 한다 (그날 결제가 통째로 빠지지 않게)
		try {
			expireEnded();
		} catch (RuntimeException e) {
			log.error("만료할 이용권을 찾다 오류가 났다", e);
		}
		renewDue();
	}

	private void expireEnded() {
		for (Long subscriptionId : subscriptionService.findSubscriptionIdsToExpire()) {
			try {
				subscriptionService.expireIfEnded(subscriptionId);
			} catch (RuntimeException e) {
				log.error("이용권을 만료하다 오류가 났다: subscriptionId={}", subscriptionId, e);
			}
		}
	}

	private void renewDue() {
		for (Long subscriptionId : subscriptionService.findSubscriptionIdsDueForRenewal()) {
			try {
				subscriptionService.renew(subscriptionId);
			} catch (RuntimeException e) {
				// 한 이용권이 실패해도 다음 이용권은 계속한다. 결제 도중이었으면 주문이 확인 필요로 남아 결제 확인 스케줄러가 확정한다
				log.error("정기결제하다 오류가 났다: subscriptionId={}", subscriptionId, e);
			}
		}
	}
}
