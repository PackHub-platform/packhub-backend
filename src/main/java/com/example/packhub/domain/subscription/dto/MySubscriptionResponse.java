package com.example.packhub.domain.subscription.dto;

import com.example.packhub.domain.subscription.entity.BillingCycle;
import com.example.packhub.domain.subscription.entity.Payment;
import com.example.packhub.domain.subscription.entity.PaymentMethod;
import com.example.packhub.domain.subscription.entity.PaymentStatus;
import com.example.packhub.domain.subscription.entity.Plan;
import com.example.packhub.domain.subscription.entity.PlanCode;
import com.example.packhub.domain.subscription.entity.Subscription;
import com.example.packhub.domain.subscription.entity.SubscriptionStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record MySubscriptionResponse(
	Long subscriptionId,
	SubscriptionStatus status,
	PlanSummary plan,
	PlanSummary pendingPlan,
	BillingCycle billingCycle,
	Long price,
	Long nextBillingAmount,
	LocalDate currentPeriodStart,
	LocalDate currentPeriodEnd,
	LocalDate nextBillingDate,
	boolean autoRenew,
	PaymentMethodSummary paymentMethod,
	String customerKey,
	List<RecentPayment> recentPayments
) {

	/**
	 * 결제수단은 자동결제할 카드다. 카드 없이 시작한 이용권(관리자 지급 등)이면 null이다.
	 * 다음 결제 금액은 자동결제가 꺼져 있으면(해지 예약) null이고, 플랜 변경 예약이 있으면 바뀔 플랜의 가격이다.
	 *
	 * @param pendingPlan 다음 결제일부터 바뀔 플랜. 변경 예약이 없으면 null
	 *
	 * @param customerKey 토스 구매자 ID. 결제수단을 바꿀 때 카드 등록창(requestBillingAuth)을 여는 데 쓴다.
	 *                    결제한 적 없이 받은 이용권(관리자 지급 등)이면 null이다
	 */
	public static MySubscriptionResponse of(Subscription subscription, Plan plan, Plan pendingPlan,
		PaymentMethod paymentMethod, String customerKey, List<Payment> recentPayments) {
		Long price = plan.priceOf(subscription.getBillingCycle());
		Long nextPrice = pendingPlan == null ? price : pendingPlan.priceOf(subscription.getBillingCycle());
		return new MySubscriptionResponse(
			subscription.getSubscriptionId(),
			subscription.getStatus(),
			PlanSummary.from(plan),
			pendingPlan == null ? null : PlanSummary.from(pendingPlan),
			subscription.getBillingCycle(),
			price,
			subscription.isAutoRenew() ? nextPrice : null,
			subscription.getCurrentPeriodStart(),
			subscription.getCurrentPeriodEnd(),
			subscription.getNextBillingDate(),
			subscription.isAutoRenew(),
			paymentMethod == null ? null : PaymentMethodSummary.from(paymentMethod),
			customerKey,
			recentPayments.stream().map(RecentPayment::from).toList());
	}

	public record PlanSummary(Long planId, PlanCode code, String name) {

		static PlanSummary from(Plan plan) {
			return new PlanSummary(plan.getPlanId(), plan.getCode(), plan.getName());
		}
	}

	/** 카드 표시용. cardLast4는 토스가 일부를 가려서 주므로 '123*'처럼 *가 들어갈 수 있고, expiresYm은 토스가 주지 않아 null이다 */
	public record PaymentMethodSummary(String cardBrand, String cardLast4, String expiresYm) {

		public static PaymentMethodSummary from(PaymentMethod method) {
			return new PaymentMethodSummary(method.getCardBrand(), method.getCardLast4(), method.getExpiresYm());
		}
	}

	public record RecentPayment(
		Long paymentId,
		String orderNo,
		String planName,
		Long amount,
		PaymentStatus status,
		LocalDateTime paidAt
	) {

		static RecentPayment from(Payment payment) {
			return new RecentPayment(payment.getPaymentId(), payment.getOrderNo(), payment.getPlanNameSnapshot(),
				payment.getAmount(), payment.getStatus(), payment.getPaidAt());
		}
	}
}
