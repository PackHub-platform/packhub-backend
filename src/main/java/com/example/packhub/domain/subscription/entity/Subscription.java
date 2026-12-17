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

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Subscription extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long subscriptionId;

	@Column(nullable = false)
	private Long memberId;

	@Column(nullable = false)
	private Long planId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private SubscriptionStatus status;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private GrantType grantType;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private BillingCycle billingCycle;

	@Column(nullable = false)
	private LocalDate currentPeriodStart;

	@Column(nullable = false)
	private LocalDate currentPeriodEnd;

	private LocalDate nextBillingDate;

	@Column(nullable = false)
	private boolean autoRenew;

	private Long paymentMethodId;

	private Long pendingPlanId;

	private LocalDateTime cancelRequestedAt;

	private LocalDate freeUntil;

	/** 자동결제 해지 예약: 이용은 이용기간 끝까지 계속하고, 다음 결제일의 결제는 하지 않는다 (환불 없음) */
	public void scheduleCancel() {
		if (status == SubscriptionStatus.CANCEL_SCHEDULED) {
			return;
		}
		this.status = SubscriptionStatus.CANCEL_SCHEDULED;
		this.autoRenew = false;
		this.nextBillingDate = null;
		this.cancelRequestedAt = LocalDateTime.now();
		this.pendingPlanId = null; // 다음 결제가 없으니 플랜 변경 예약도 지운다
	}

	/** 해지 예약 취소: 자동결제를 다시 켠다. 다음 결제일은 이용기간이 끝난 다음 날이다 */
	public void resume() {
		if (status != SubscriptionStatus.CANCEL_SCHEDULED) {
			return;
		}
		this.status = SubscriptionStatus.ACTIVE;
		this.autoRenew = true;
		this.nextBillingDate = currentPeriodEnd.plusDays(1);
		this.cancelRequestedAt = null;
	}

	/**
	 * 다음 결제일부터 쓸 플랜을 예약한다 (차액 없음). 현재 플랜을 고르면 예약을 지운다.
	 * 실제로 planId를 바꾸는 것은 다음 결제일의 정기결제다.
	 */
	public void changePlan(Long planId) {
		this.pendingPlanId = planId.equals(this.planId) ? null : planId;
	}

	public boolean isCancelScheduled() {
		return status == SubscriptionStatus.CANCEL_SCHEDULED;
	}

	/** 다음 정기결제부터 쓸 카드를 바꾼다 */
	public void changePaymentMethod(Long paymentMethodId) {
		this.paymentMethodId = paymentMethodId;
	}

	/**
	 * 유료 결제로 이용권을 시작한다. 이용기간은 시작일부터 1개월(또는 1년)이고, 다음 결제일은 끝난 다음 날이다.
	 *
	 * @param paymentMethodId 다음 결제일에 자동결제할 카드
	 */
	public static Subscription startPaid(Long memberId, Long planId, BillingCycle billingCycle, LocalDate start,
		Long paymentMethodId) {
		Subscription subscription = new Subscription();
		subscription.memberId = memberId;
		subscription.planId = planId;
		subscription.status = SubscriptionStatus.ACTIVE;
		subscription.grantType = GrantType.PAID;
		subscription.billingCycle = billingCycle;
		subscription.currentPeriodStart = start;
		subscription.currentPeriodEnd = billingCycle.periodEnd(start);
		subscription.nextBillingDate = subscription.currentPeriodEnd.plusDays(1);
		subscription.autoRenew = true;
		subscription.paymentMethodId = paymentMethodId;
		return subscription;
	}
}
