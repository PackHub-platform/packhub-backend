package com.example.packhub.domain.subscription.dto;

import com.example.packhub.domain.subscription.entity.BillingCycle;
import com.example.packhub.domain.subscription.entity.Payment;
import com.example.packhub.domain.subscription.entity.PaymentStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 결제 내역 한 건 (11-9 목록·상세 공용). 주문 상태 조회에도 쓴다.
 * 결제되지 않은 주문은 paidAt·이용기간·영수증이 null이고, 실패한 주문은 failureReason에 토스 안내 문구가 있다.
 *
 * @param methodSummary 결제 당시 카드 요약 (예: 현대카드 · 123*). 결제 완료 전에는 null
 * @param orderedAt     주문(결제 요청) 시각. 결제일이 없는 실패 건은 이 값을 보여 준다
 */
public record PaymentResponse(
	Long paymentId,
	String orderNo,
	String planName,
	BillingCycle billingCycle,
	Long amount,
	PaymentStatus status,
	String methodSummary,
	LocalDateTime orderedAt,
	LocalDateTime paidAt,
	LocalDate periodStart,
	LocalDate periodEnd,
	String receiptUrl,
	String failureReason
) {

	public static PaymentResponse from(Payment payment) {
		return new PaymentResponse(payment.getPaymentId(), payment.getOrderNo(), payment.getPlanNameSnapshot(),
			payment.getBillingCycle(), payment.getAmount(), payment.getStatus(), payment.getMethodSummary(),
			payment.getCreatedAt(), payment.getPaidAt(), payment.getPeriodStart(), payment.getPeriodEnd(),
			payment.getReceiptUrl(), payment.getFailureReason());
	}
}
