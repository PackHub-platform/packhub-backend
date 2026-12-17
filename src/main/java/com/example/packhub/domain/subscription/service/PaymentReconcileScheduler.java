package com.example.packhub.domain.subscription.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 승인 결과를 모르는(UNCONFIRMED) 주문을 1분마다 토스에 다시 조회해 확정한다.
 * 토스 웹훅은 자동결제 승인 결과를 알려 주지 않아서 서버가 직접 조회한다.
 * 서버가 한 대라 여러 서버가 같은 주문을 동시에 처리하는 경우는 생각하지 않는다 (같은 주문은 행 잠금으로 차례대로 처리된다).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentReconcileScheduler {

	private final SubscriptionService subscriptionService;

	@Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT1M")
	public void reconcileUnconfirmedPayments() {
		for (String orderNo : subscriptionService.findUnconfirmedOrderNos()) {
			try {
				subscriptionService.reconcile(orderNo);
			} catch (RuntimeException e) {
				// 한 주문이 실패해도 다음 주문은 계속 확인한다. 실패한 주문은 다음 실행 때 다시 확인한다
				log.error("결과를 모르는 결제를 확인하다 오류가 났다: orderNo={}", orderNo, e);
			}
		}
	}
}
