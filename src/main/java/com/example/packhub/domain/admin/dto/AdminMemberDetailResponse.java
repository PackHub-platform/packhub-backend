package com.example.packhub.domain.admin.dto;

import com.example.packhub.domain.member.entity.MemberStatus;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.subscription.entity.BillingCycle;
import com.example.packhub.domain.subscription.entity.GrantType;
import com.example.packhub.domain.subscription.entity.Payment;
import com.example.packhub.domain.subscription.entity.PaymentStatus;
import com.example.packhub.domain.subscription.entity.Plan;
import com.example.packhub.domain.subscription.entity.Subscription;
import com.example.packhub.domain.subscription.entity.SubscriptionStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 관리자 회원 통합 관리 팝업 (15-2 일반회원, 15-3 기업회원).
 *
 * @param companyName 업체명. 업체를 등록하지 않았거나 삭제됐으면 null (일반회원도 null)
 * @param memo         가장 최근에 저장한 변경 사유. 없으면 null. 팝업의 사유 칸에 채운다
 * @param subscription 이용 중인 이용권 (15-3). 없거나 일반회원이면 null
 * @param payments     최근 결제 5건, 최신 순 (15-3). 결제 대기(PENDING)는 빼고 실패·확인 중은 포함한다. 일반회원은 빈 배열
 */
public record AdminMemberDetailResponse(
	Long memberId,
	MemberType memberType,
	String name,
	String companyName,
	MemberStatus status,
	Memo memo,
	SubscriptionDetail subscription,
	List<PaymentRow> payments
) {

	/** @param updatedByName 마지막으로 저장한 관리자의 이름 */
	public record Memo(String content, LocalDateTime updatedAt, String updatedByName) {
	}

	/**
	 * 이용권 관리 칸 ("현재 유료 · 29,000원 · 2026.10.31까지", 자동결제).
	 *
	 * @param monthlyPrice    플랜의 월 가격. 상담형(파트너)은 null
	 * @param grantType       PAID(유료), ADMIN_FREE(관리자 무료)
	 * @param nextBillingDate 다음 결제일. 갱신 중단(해지 예약)이면 null
	 * @param autoRenew       자동결제. false면 갱신 중단
	 */
	public record SubscriptionDetail(String planName, Long monthlyPrice, BillingCycle billingCycle,
		GrantType grantType, SubscriptionStatus status, LocalDate currentPeriodStart, LocalDate currentPeriodEnd,
		LocalDate nextBillingDate, boolean autoRenew) {

		public static SubscriptionDetail of(Subscription subscription, Plan plan) {
			return new SubscriptionDetail(plan.getName(), plan.getMonthlyPrice(), subscription.getBillingCycle(),
				subscription.getGrantType(), subscription.getStatus(), subscription.getCurrentPeriodStart(),
				subscription.getCurrentPeriodEnd(), subscription.getNextBillingDate(), subscription.isAutoRenew());
		}
	}

	/**
	 * 결제 내역 한 줄 ("2026.10.01 · 29,000원 · 결제 완료").
	 *
	 * @param orderedAt 주문 시각. 결제되지 않은 건은 paidAt이 null이라 날짜 칸에 이 값을 쓴다
	 */
	public record PaymentRow(String orderNo, String planName, Long amount, PaymentStatus status,
		LocalDateTime orderedAt, LocalDateTime paidAt) {

		public static PaymentRow from(Payment payment) {
			return new PaymentRow(payment.getOrderNo(), payment.getPlanNameSnapshot(), payment.getAmount(),
				payment.getStatus(), payment.getCreatedAt(), payment.getPaidAt());
		}
	}
}
