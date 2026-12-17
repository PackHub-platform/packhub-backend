package com.example.packhub.domain.subscription.service;

import com.example.packhub.domain.business.service.BusinessVerificationService;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.member.service.CompanyMemberValidator;
import com.example.packhub.domain.subscription.dto.ConfirmRequest;
import com.example.packhub.domain.subscription.dto.ConfirmResponse;
import com.example.packhub.domain.subscription.dto.MySubscriptionResponse;
import com.example.packhub.domain.subscription.dto.OrderRequest;
import com.example.packhub.domain.subscription.dto.OrderResponse;
import com.example.packhub.domain.subscription.dto.PlanResponse;
import com.example.packhub.domain.subscription.entity.BillingCycle;
import com.example.packhub.domain.subscription.entity.CardKind;
import com.example.packhub.domain.subscription.entity.Payment;
import com.example.packhub.domain.subscription.entity.PaymentMethod;
import com.example.packhub.domain.subscription.entity.PaymentStatus;
import com.example.packhub.domain.subscription.entity.Plan;
import com.example.packhub.domain.subscription.entity.Subscription;
import com.example.packhub.domain.subscription.entity.SubscriptionStatus;
import com.example.packhub.domain.subscription.repository.PaymentMethodRepository;
import com.example.packhub.domain.subscription.repository.PaymentRepository;
import com.example.packhub.domain.subscription.repository.PlanRepository;
import com.example.packhub.domain.subscription.repository.SubscriptionRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import com.example.packhub.global.toss.TossCardCompany;
import com.example.packhub.global.toss.TossPaymentsClient;
import com.example.packhub.global.toss.TossPaymentsException;
import com.example.packhub.global.toss.dto.TossBilling;
import com.example.packhub.global.toss.dto.TossCard;
import com.example.packhub.global.toss.dto.TossPayment;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이용권·결제 (토스페이먼츠 자동결제).
 * 1. 결제 요청: Payment를 PENDING 주문으로 저장하고, 토스 카드 등록창에 쓸 customerKey를 돌려준다.
 * 2. 프론트가 토스 카드 등록창(requestBillingAuth)을 띄우고, successUrl로 authKey를 받는다.
 * 3. 결제 승인: authKey로 빌링키를 발급받고, 빌링키로 첫 결제를 승인한 뒤 카드·이용권을 저장한다.
 * 결제 요청·승인은 사업자 인증을 마친 기업회원만 할 수 있다. 현재 이용권 조회는 누구나 할 수 있고, 일반회원은 이용권이 없어 빈 응답이다.
 * TODO(기말): 다음 결제일마다 빌링키로 자동결제(스케줄러), 실패 재시도·만료, 해지, 카드 변경, 환불, 웹훅, 토스와 결제 내역 대사.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SubscriptionService {

	/**
	 * 이용 중으로 보는 상태. 이 상태이면서 종료일(currentPeriodEnd)이 오늘 이후인 이용권이 있으면 새로 결제할 수 없다.
	 * 종료일 당일까지 이용할 수 있다 (다음 결제일이 종료일 다음 날).
	 * TODO(기말): 기간이 끝난 이용권의 상태를 EXPIRED로 바꾸는 처리(자동결제와 함께). 지금은 상태가 ACTIVE로 남는다.
	 */
	private static final List<SubscriptionStatus> IN_USE = List.of(SubscriptionStatus.ACTIVE,
		SubscriptionStatus.CANCEL_SCHEDULED);
	private static final DateTimeFormatter ORDER_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
	private static final int MAX_ORDER_NO_ATTEMPTS = 3;
	private static final String RESULT_UNKNOWN_MESSAGE = "결제 결과를 확인하지 못했습니다. 카드 결제 내역을 확인한 뒤 다시 시도해 주세요.";

	private final PlanRepository planRepository;
	private final SubscriptionRepository subscriptionRepository;
	private final PaymentRepository paymentRepository;
	private final PaymentMethodRepository paymentMethodRepository;
	private final MemberRepository memberRepository;
	private final CompanyMemberValidator companyMemberValidator;
	private final BusinessVerificationService businessVerificationService;
	private final TossPaymentsClient tossPaymentsClient;
	private final BillingKeyEncryptor billingKeyEncryptor;

	public List<PlanResponse> getPlans() {
		return planRepository.findByIsActiveTrueOrderByPlanIdAsc().stream()
			.map(PlanResponse::from)
			.toList();
	}

	/**
	 * 결제 대기 주문을 저장한다. 동시에 같은 주문번호가 발급되면 주문번호 UNIQUE 제약에 걸리므로 다시 시도한다.
	 * 시도마다 저장이 따로 커밋되도록 이 메서드는 트랜잭션 없이 실행한다.
	 */
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	public OrderResponse createOrder(Long memberId, OrderRequest request) {
		companyMemberValidator.validate(memberId);
		businessVerificationService.validateApproved(memberId);
		Plan plan = getPayablePlan(request.planId());
		validateNoSubscriptionInUse(memberId);
		String customerKey = getOrCreateCustomerKey(memberId);

		for (int attempt = 1; ; attempt++) {
			try {
				Payment order = paymentRepository.saveAndFlush(
					Payment.pending(nextOrderNo(), memberId, plan, request.billingCycle()));
				return OrderResponse.of(order, customerKey);
			} catch (DataIntegrityViolationException e) {
				if (attempt == MAX_ORDER_NO_ATTEMPTS) {
					throw e;
				}
			}
		}
	}

	/**
	 * 결제 승인: 빌링키 발급 → 첫 결제 승인 → 카드·이용권 저장.
	 * 같은 회원의 승인은 한 번에 하나씩 처리한다. 회원 행을 잠근 채로 토스를 호출하므로, 다른 주문을 동시에 승인해도
	 * 뒤의 요청은 앞의 승인이 끝난 뒤 "이용 중 아님" 검사에서 걸린다 (이중 결제 방지).
	 * READ_COMMITTED인 이유: MySQL 기본(REPEATABLE READ)에서는 잠금을 기다린 뒤에도 트랜잭션 처음에 본 데이터를 계속 봐서,
	 * 앞의 승인이 저장한 이용권이 보이지 않는다.
	 * 토스에서 실패하면 주문을 FAILED로 남기고(롤백하지 않음) 400 PAYMENT_FAILED를 준다.
	 */
	@Transactional(noRollbackFor = PaymentFailedException.class, isolation = Isolation.READ_COMMITTED)
	public ConfirmResponse confirm(Long memberId, ConfirmRequest request) {
		companyMemberValidator.validate(memberId);
		businessVerificationService.validateApproved(memberId);
		memberRepository.findForUpdateByMemberId(memberId);
		Payment order = paymentRepository.findForUpdateByOrderNo(request.orderNo())
			.filter(payment -> payment.getMemberId().equals(memberId))
			.orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
		if (!order.isPending()) {
			throw new BusinessException(ErrorCode.ORDER_ALREADY_PROCESSED);
		}
		validateNoSubscriptionInUse(memberId);
		// 결제 요청 때 만들었으므로 항상 있다. 이 기능 배포 전에 만든 주문이면 없을 수 있어 새로 결제하게 한다
		String customerKey = memberRepository.findCustomerKey(memberId)
			.orElseThrow(() -> fail(order, "결제 정보를 찾을 수 없습니다. 처음부터 다시 결제해 주세요."));

		TossBilling billing = issueBillingKey(order, request.authKey(), customerKey);
		TossPayment approved = approve(order, billing.billingKey(), customerKey);

		PaymentMethod method = paymentMethodRepository.save(registerCard(memberId, billing, approved));
		Subscription subscription = subscriptionRepository.save(Subscription.startPaid(
			memberId, order.getPlanId(), order.getBillingCycle(), LocalDate.now(), method.getPaymentMethodId()));
		order.complete(subscription, method, approved.paymentKey(), approved.receiptUrl(), paidAt(approved));
		return ConfirmResponse.from(order);
	}

	/** 이용 중인 이용권이 없으면 null을 돌려준다. 최근 결제 내역에는 결제 완료(PAID) 건만 보여 준다. */
	public MySubscriptionResponse getMySubscription(Long memberId) {
		return subscriptionRepository
			.findFirstByMemberIdAndStatusInAndCurrentPeriodEndGreaterThanEqual(memberId, IN_USE, LocalDate.now())
			.map(subscription -> MySubscriptionResponse.of(
				subscription,
				planRepository.findById(subscription.getPlanId()).orElseThrow(),
				findPaymentMethod(subscription.getPaymentMethodId()),
				paymentRepository.findTop5ByMemberIdAndStatusOrderByPaymentIdDesc(memberId, PaymentStatus.PAID)))
			.orElse(null);
	}

	/** 이용 기간이 남은(종료일이 오늘 이후인) 이용권이 있는지. 업체 등록처럼 이용권이 있어야 쓸 수 있는 기능에서 확인한다 */
	public boolean hasSubscriptionInUse(Long memberId) {
		return subscriptionRepository.existsByMemberIdAndStatusInAndCurrentPeriodEndGreaterThanEqual(memberId, IN_USE,
			LocalDate.now());
	}

	private Plan getPayablePlan(Long planId) {
		Plan plan = planRepository.findById(planId)
			.filter(Plan::isActive)
			.orElseThrow(() -> new BusinessException(ErrorCode.PLAN_NOT_FOUND));
		if (plan.isConsultOnly()) {
			throw new BusinessException(ErrorCode.CONSULT_ONLY_PLAN);
		}
		return plan;
	}

	private void validateNoSubscriptionInUse(Long memberId) {
		if (hasSubscriptionInUse(memberId)) {
			throw new BusinessException(ErrorCode.SUBSCRIPTION_ALREADY_ACTIVE);
		}
	}

	private PaymentMethod findPaymentMethod(Long paymentMethodId) {
		return paymentMethodId == null ? null : paymentMethodRepository.findById(paymentMethodId).orElse(null);
	}

	/** 토스 구매자 ID. 회원마다 처음 한 번 추측할 수 없는 UUID로 만들고 계속 쓴다 (이메일·회원 ID 같은 값은 쓰면 안 된다) */
	private String getOrCreateCustomerKey(Long memberId) {
		return memberRepository.findCustomerKey(memberId).orElseGet(() -> {
			memberRepository.assignCustomerKey(memberId, UUID.randomUUID().toString());
			return memberRepository.findCustomerKey(memberId).orElseThrow();
		});
	}

	private TossBilling issueBillingKey(Payment order, String authKey, String customerKey) {
		try {
			return tossPaymentsClient.issueBillingKey(authKey, customerKey);
		} catch (TossPaymentsException e) {
			// 결과를 모르는 경우(타임아웃)도 실패로 본다. 빌링키가 발급됐더라도 결제 전이라 돈은 나가지 않는다
			throw fail(order, e.getMessage());
		}
	}

	/**
	 * 빌링키로 첫 결제를 승인한다. 금액은 프론트가 보낸 값이 아니라 저장된 주문 금액이다.
	 * 타임아웃·토스 서버 오류로 결과를 모르면 주문번호로 결제를 조회해, 승인됐으면 성공으로 이어 간다.
	 * 실패하면 이번에 받은 빌링키는 쓸 일이 없으므로 토스에서 지운다.
	 */
	private TossPayment approve(Payment order, String billingKey, String customerKey) {
		try {
			return tossPaymentsClient.approveBilling(billingKey, customerKey, order.getAmount(), order.getOrderNo(),
				orderName(order));
		} catch (TossPaymentsException e) {
			if (e.isResultUnknown()) {
				Optional<TossPayment> approved = findApprovedPayment(order);
				if (approved.isPresent()) {
					return approved.get();
				}
			}
			deleteBillingKeyQuietly(billingKey);
			throw fail(order, e.isResultUnknown() ? RESULT_UNKNOWN_MESSAGE : e.getMessage());
		}
	}

	private Optional<TossPayment> findApprovedPayment(Payment order) {
		try {
			return tossPaymentsClient.findPaymentByOrderId(order.getOrderNo())
				.filter(TossPayment::isDone)
				.filter(payment -> order.getAmount().equals(payment.totalAmount()));
		} catch (TossPaymentsException e) {
			log.error("결제 결과를 확인하지 못했다. 토스 상점관리자에서 직접 확인해야 한다: orderNo={}", order.getOrderNo(), e);
			return Optional.empty();
		}
	}

	private void deleteBillingKeyQuietly(String billingKey) {
		try {
			tossPaymentsClient.deleteBillingKey(billingKey);
		} catch (TossPaymentsException e) {
			log.warn("쓰지 않는 빌링키를 지우지 못했다 (결제에는 영향 없음)", e);
		}
	}

	private PaymentFailedException fail(Payment order, String reason) {
		order.fail(reason);
		return new PaymentFailedException(reason);
	}

	/** 카드 정보는 빌링키 발급 응답을 쓰고, 없으면 결제 승인 응답을 쓴다 */
	private PaymentMethod registerCard(Long memberId, TossBilling billing, TossPayment approved) {
		TossCard card = billing.card() != null ? billing.card() : approved.card();
		String issuerCode = card == null ? null : card.issuerCode();
		return PaymentMethod.registerCard(memberId, billingKeyEncryptor.encrypt(billing.billingKey()),
			TossCardCompany.nameOf(issuerCode),
			card == null ? null : CardKind.fromToss(card.cardType()),
			card == null ? null : card.number());
	}

	/** 토스 결제창·영수증에 보이는 상품명 (예: PackHub Basic 월간 이용권) */
	private static String orderName(Payment order) {
		String cycle = order.getBillingCycle() == BillingCycle.MONTHLY ? "월간" : "연간";
		return order.getPlanNameSnapshot() + " " + cycle + " 이용권";
	}

	/** 토스 승인 시각(+09:00)을 서버 시간대의 LocalDateTime으로 바꾼다. 다른 시각 컬럼과 기준을 맞추기 위해서다 */
	private static LocalDateTime paidAt(TossPayment approved) {
		return approved.approvedAt() == null
			? LocalDateTime.now()
			: approved.approvedAt().atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
	}

	/** 주문번호 PH-YYYYMMDD-NNNNNN. 뒤 6자리는 오늘 마지막 번호 + 1이고, 날짜가 바뀌면 000001부터 다시 시작한다. */
	private String nextOrderNo() {
		String prefix = "PH-" + LocalDate.now().format(ORDER_DATE) + "-";
		int last = paymentRepository.findTopByOrderNoStartingWithOrderByOrderNoDesc(prefix)
			.map(payment -> Integer.parseInt(payment.getOrderNo().substring(prefix.length())))
			.orElse(0);
		return prefix + "%06d".formatted(last + 1);
	}
}
