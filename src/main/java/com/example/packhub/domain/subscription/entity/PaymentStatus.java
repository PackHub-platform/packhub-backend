package com.example.packhub.domain.subscription.entity;

/**
 * UNCONFIRMED: 승인 결과를 확인하지 못한 주문(타임아웃 등). 실제로 결제됐을 수 있어 실패로 보지 않고,
 * 토스에 다시 조회해 PAID나 FAILED로 확정한다 (SubscriptionService.reconcile).
 */
public enum PaymentStatus {
	PENDING, UNCONFIRMED, PAID, FAILED, CANCELED, REFUNDED
}
