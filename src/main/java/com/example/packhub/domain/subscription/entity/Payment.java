package com.example.packhub.domain.subscription.entity;

import com.example.packhub.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 결제 요청 때 PENDING(결제 대기) 주문으로 만들고, 결제 승인 때 구독·이용기간을 채워 PAID로 바꾼다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment extends BaseTimeEntity {

	private static final int FAILURE_REASON_LENGTH = 255;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long paymentId;

	@Column(nullable = false, length = 30, unique = true)
	private String orderNo;

	@Column(nullable = false)
	private Long memberId;

	private Long subscriptionId;

	@Column(nullable = false)
	private Long planId;

	@Column(nullable = false, length = 50)
	private String planNameSnapshot;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private BillingCycle billingCycle;

	@Column(nullable = false)
	private Long amount;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private PaymentStatus status;

	private Long paymentMethodId;

	@Column(length = 50)
	private String methodSummary;

	/** 토스 paymentKey (최대 200자, 불투명한 값) */
	@Column(length = 200)
	private String pgTransactionId;

	private LocalDate periodStart;

	private LocalDate periodEnd;

	private LocalDateTime paidAt;

	@Column(length = FAILURE_REASON_LENGTH)
	private String failureReason;

	@Column(length = 500)
	private String receiptUrl;

	/** 결제 요청: 결제 대기 주문을 만든다. 금액은 플랜 가격으로 서버가 정하고, 이용권 이름은 이 시점 값을 남긴다(스냅샷). */
	public static Payment pending(String orderNo, Long memberId, Plan plan, BillingCycle billingCycle) {
		Payment payment = new Payment();
		payment.orderNo = orderNo;
		payment.memberId = memberId;
		payment.planId = plan.getPlanId();
		payment.planNameSnapshot = plan.getName();
		payment.billingCycle = billingCycle;
		payment.amount = plan.priceOf(billingCycle);
		payment.status = PaymentStatus.PENDING;
		return payment;
	}

	/**
	 * 정기결제 주문: 이용권과 카드를 처음부터 연결한다. 결제수단 요약도 이때 남겨, 실패한 결제도 어떤 카드였는지 보이게 한다.
	 * 이용기간은 결제에 성공하면 complete에서 채운다.
	 */
	public static Payment renewal(String orderNo, Subscription subscription, Plan plan, PaymentMethod method) {
		Payment payment = pending(orderNo, subscription.getMemberId(), plan, subscription.getBillingCycle());
		payment.subscriptionId = subscription.getSubscriptionId();
		payment.paymentMethodId = method.getPaymentMethodId();
		payment.methodSummary = method.summary();
		return payment;
	}

	/** 정기결제 주문인지 (첫 결제 주문은 결제에 성공해야 이용권이 생긴다) */
	public boolean isRenewal() {
		return subscriptionId != null;
	}

	/**
	 * 결제 승인: 시작된 구독·이용기간과 결제 결과를 연결하고 결제 완료로 바꾼다.
	 * 결제수단 요약은 이 시점 값을 남긴다(스냅샷). 나중에 카드를 바꿔도 이 결제의 표시는 바뀌지 않는다.
	 *
	 * @param pgPaymentKey 토스 paymentKey
	 */
	public void complete(Subscription subscription, PaymentMethod method, String pgPaymentKey, String receiptUrl,
		LocalDateTime paidAt) {
		this.subscriptionId = subscription.getSubscriptionId();
		this.periodStart = subscription.getCurrentPeriodStart();
		this.periodEnd = subscription.getCurrentPeriodEnd();
		this.paymentMethodId = method.getPaymentMethodId();
		this.methodSummary = method.summary();
		this.pgTransactionId = pgPaymentKey;
		this.receiptUrl = receiptUrl;
		this.paidAt = paidAt;
		this.status = PaymentStatus.PAID;
	}

	/** 빌링키를 발급받은 카드를 연결한다. 승인 결과를 모를 때도 나중에 이 카드로 이용권을 만들거나 빌링키를 지울 수 있다. */
	public void attachPaymentMethod(PaymentMethod method) {
		this.paymentMethodId = method.getPaymentMethodId();
	}

	/** 승인 결과를 확인하지 못했다. 실제로 결제됐을 수 있어 실패로 두지 않고 다시 조회해 확정한다. */
	public void markUnconfirmed() {
		this.status = PaymentStatus.UNCONFIRMED;
	}

	/** 결제 실패: 사유를 남긴다. 실패한 주문은 다시 쓰지 않고, 다시 결제하려면 새 주문을 만든다. */
	public void fail(String reason) {
		this.failureReason = reason != null && reason.length() > FAILURE_REASON_LENGTH
			? reason.substring(0, FAILURE_REASON_LENGTH) : reason;
		this.status = PaymentStatus.FAILED;
	}

	public boolean isPending() {
		return status == PaymentStatus.PENDING;
	}

	public boolean isUnconfirmed() {
		return status == PaymentStatus.UNCONFIRMED;
	}
}
