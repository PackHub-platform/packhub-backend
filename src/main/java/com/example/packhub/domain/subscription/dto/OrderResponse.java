package com.example.packhub.domain.subscription.dto;

import com.example.packhub.domain.subscription.entity.BillingCycle;
import com.example.packhub.domain.subscription.entity.Payment;

/**
 * @param customerKey 토스 SDK의 tossPayments.payment({ customerKey })에 넣을 구매자 ID. 회원마다 하나로 고정이다
 */
public record OrderResponse(
	String orderNo,
	Long planId,
	String planName,
	BillingCycle billingCycle,
	Long amount,
	String customerKey
) {

	public static OrderResponse of(Payment order, String customerKey) {
		return new OrderResponse(order.getOrderNo(), order.getPlanId(), order.getPlanNameSnapshot(),
			order.getBillingCycle(), order.getAmount(), customerKey);
	}
}
