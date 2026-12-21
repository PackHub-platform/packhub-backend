package com.example.packhub.domain.subscription.service;

import com.example.packhub.domain.business.service.BusinessVerificationService;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberStatus;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.member.service.CompanyMemberValidator;
import com.example.packhub.domain.subscription.dto.ConfirmRequest;
import com.example.packhub.domain.subscription.dto.ConfirmResponse;
import com.example.packhub.domain.subscription.dto.MySubscriptionResponse;
import com.example.packhub.domain.subscription.dto.MySubscriptionResponse.PaymentMethodSummary;
import com.example.packhub.domain.subscription.dto.PaymentMethodChangeRequest;
import com.example.packhub.domain.subscription.dto.PlanChangeRequest;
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
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 이용권·결제 (토스페이먼츠 자동결제).
 * 1. 결제 요청: Payment를 PENDING 주문으로 저장하고, 토스 카드 등록창에 쓸 customerKey를 돌려준다.
 * 2. 프론트가 토스 카드 등록창(requestBillingAuth)을 띄우고, successUrl로 authKey를 받는다.
 * 3. 결제 승인: authKey로 빌링키를 발급받고, 빌링키로 첫 결제를 승인한 뒤 카드·이용권을 저장한다.
 * 4. 정기결제: 다음 결제일에 저장된 카드로 결제한다 (SubscriptionRenewalScheduler). 실패하면 하루 간격으로 3번 더 시도하고, 끝내 실패하면 만료한다.
 * 결제 요청·승인은 사업자 인증을 마친 기업회원만 할 수 있다. 현재 이용권 조회는 누구나 할 수 있고, 일반회원은 이용권이 없어 빈 응답이다.
 * TODO: 환불, 웹훅, 토스와 결제 내역 대사.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SubscriptionService {

	/** 정기결제는 결제일 포함 최대 이 횟수만큼 하루 간격으로 시도한다 (첫 시도 + 재시도 3번, 2026-12-17 대표님 결정) */
	private static final int MAX_RENEWAL_ATTEMPTS = 4;
	private static final DateTimeFormatter ORDER_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
	private static final int MAX_ORDER_NO_ATTEMPTS = 3;
	/** 결제 요청 후 이 시간 안에 승인해야 한다. 카드 등록·본인인증에 충분하고, 그사이 플랜 가격이 바뀔 가능성은 작다 */
	private static final Duration ORDER_VALID_FOR = Duration.ofMinutes(30);
	private static final String NOT_APPROVED_MESSAGE = "결제가 승인되지 않았습니다. 다시 결제해 주세요.";
	/** 토스 결제 상태 중 돈이 나가지 않은 것이 확실한 상태 (승인 실패, 유효시간 만료, 취소) */
	private static final Set<String> NOT_APPROVED_STATUSES = Set.of("ABORTED", "EXPIRED", "CANCELED");
	/** 결과를 모르게 된 뒤 이 시간이 지나도 토스에 결제가 없으면 결제되지 않은 것으로 본다 */
	private static final Duration NOT_FOUND_FAIL_AFTER = Duration.ofMinutes(10);
	/** 결과를 모르게 된 뒤 이 시간이 지나도 확정되지 않으면 운영자가 직접 확인하도록 에러 로그를 남긴다 */
	private static final Duration OPERATOR_CHECK_AFTER = Duration.ofMinutes(30);

	private final PlanRepository planRepository;
	private final SubscriptionRepository subscriptionRepository;
	private final PaymentRepository paymentRepository;
	private final PaymentMethodRepository paymentMethodRepository;
	private final MemberRepository memberRepository;
	private final CompanyMemberValidator companyMemberValidator;
	private final BusinessVerificationService businessVerificationService;
	private final TossPaymentsClient tossPaymentsClient;
	private final BillingKeyEncryptor billingKeyEncryptor;
	private final PlatformTransactionManager transactionManager;

	/** 로컬·개발 서버에서만 true. 결제 승인 요청의 TossPayments-Test-Code(토스 에러 재현)를 토스로 넘긴다 */
	@Value("${packhub.toss.test-code-enabled:false}")
	private boolean testCodeEnabled;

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
		validateNotWithdrawn(memberRepository.findById(memberId).orElseThrow());
		businessVerificationService.validateApproved(memberId);
		Plan plan = getPayablePlan(request.planId());
		validateNoSubscriptionInUse(memberId);
		validateNoUnconfirmedPayment(memberId);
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
	 * 결제 승인: 빌링키 발급 → 카드(빌링키) 저장 → 첫 결제 승인 → 이용권 저장.
	 * 두 단계로 나눠 각각 커밋한다.
	 * 1. 빌링키를 발급받아 카드를 저장하고, 주문을 결과 확인 필요(UNCONFIRMED)로 바꾼다.
	 * 2. 결제하고 결과에 따라 이용권 생성 / 실패 / 확인 필요로 남긴다.
	 * 결제 도중 예상 밖 오류가 나거나 서버가 꺼져도 주문이 UNCONFIRMED로 남아 있어, 결제 확인 스케줄러(reconcile)가
	 * 토스에 조회해 확정한다. 한 트랜잭션이면 토스는 결제했는데 주문·카드 기록이 롤백되어 사라질 수 있다.
	 * 같은 회원의 승인은 한 번에 하나씩 처리한다 (두 단계 모두 회원 행을 잠근다). 1단계가 끝나면 주문이 UNCONFIRMED라,
	 * 다른 주문을 동시에 승인해도 뒤의 요청은 "확인 중인 결제 있음"이나 "이용 중" 검사에서 걸린다 (이중 결제 방지).
	 * READ_COMMITTED인 이유: MySQL 기본(REPEATABLE READ)에서는 잠금을 기다린 뒤에도 트랜잭션 처음에 본 데이터를 계속 봐서,
	 * 앞의 승인이 저장한 주문·이용권이 보이지 않는다.
	 * 토스에서 실패하면 주문을 FAILED로 남기고 400 PAYMENT_FAILED를 준다.
	 * 승인 결과를 모르면 주문을 UNCONFIRMED로, 카드(빌링키)도 그대로 남기고 503 PAYMENT_RESULT_UNKNOWN을 준다.
	 *
	 * @param testCode 프론트가 보낸 TossPayments-Test-Code. 설정(packhub.toss.test-code-enabled)이 켜진 서버에서만 결제 승인에 붙인다
	 */
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	public ConfirmResponse confirm(Long memberId, ConfirmRequest request, String testCode) {
		TransactionTemplate transaction = readCommittedTransaction();
		String billingFailure = transaction.execute(status -> prepareConfirm(memberId, request));
		if (billingFailure != null) {
			throw new PaymentFailedException(billingFailure);
		}
		ConfirmOutcome outcome;
		try {
			outcome = transaction.execute(status -> approveOrder(request.orderNo(), testCodeEnabled ? testCode : null));
		} catch (RuntimeException e) {
			// 주문은 1단계에서 UNCONFIRMED로 커밋했으므로 결제 확인 스케줄러가 확정한다
			log.error("결제 승인 도중 오류가 났다. 결제 확인 스케줄러가 다시 조회한다: orderNo={}", request.orderNo(), e);
			throw new PaymentResultUnknownException();
		}
		if (outcome.response() != null) {
			return outcome.response();
		}
		if (outcome.failureReason() != null) {
			throw new PaymentFailedException(outcome.failureReason());
		}
		throw new PaymentResultUnknownException();
	}

	/**
	 * 결제 승인 1단계: 검사 → 빌링키 발급 → 카드 저장 → 주문을 UNCONFIRMED로. 빌링키 발급에 실패하면 주문을 FAILED로 바꾸고
	 * 실패 사유를 돌려준다 (이 트랜잭션은 커밋된다). 성공하면 null.
	 */
	private String prepareConfirm(Long memberId, ConfirmRequest request) {
		companyMemberValidator.validate(memberId);
		businessVerificationService.validateApproved(memberId);
		validateNotWithdrawn(memberRepository.findForUpdateByMemberId(memberId).orElseThrow());
		Payment order = paymentRepository.findForUpdateByOrderNo(request.orderNo())
			.filter(payment -> payment.getMemberId().equals(memberId))
			.orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
		if (!order.isPending()) {
			throw new BusinessException(ErrorCode.ORDER_ALREADY_PROCESSED);
		}
		// 오래된 주문은 승인하지 않는다. 상태는 PENDING 그대로 둔다 (결제 내역에 보이지 않게)
		if (order.getCreatedAt().isBefore(LocalDateTime.now().minus(ORDER_VALID_FOR))) {
			throw new BusinessException(ErrorCode.ORDER_EXPIRED);
		}
		validateNoSubscriptionInUse(memberId);
		validateNoUnconfirmedPayment(memberId);
		// 결제 요청 때 만들었으므로 항상 있다. 이 기능 배포 전에 만든 주문이면 없을 수 있어 새로 결제하게 한다
		Optional<String> customerKey = memberRepository.findCustomerKey(memberId);
		if (customerKey.isEmpty()) {
			return failOrder(order, "결제 정보를 찾을 수 없습니다. 처음부터 다시 결제해 주세요.");
		}

		TossBilling billing;
		try {
			billing = tossPaymentsClient.issueBillingKey(request.authKey(), customerKey.get());
		} catch (TossPaymentsException e) {
			// 결과를 모르는 경우(타임아웃)도 실패로 본다. 빌링키가 발급됐더라도 결제 전이라 돈은 나가지 않는다
			return failOrder(order, e.getMessage());
		}
		PaymentMethod method = paymentMethodRepository.save(registerCard(memberId, billing));
		order.attachPaymentMethod(method);
		order.markUnconfirmed();
		return null;
	}

	/**
	 * 결제 승인 2단계: 1단계에서 저장한 카드로 결제한다. 금액은 프론트가 보낸 값이 아니라 저장된 주문 금액이다.
	 * 결제되면 이용권을 만들고, 거절되면 주문을 FAILED로 바꾸고 이번에 받은 빌링키를 지운다. 결과를 모르면 그대로 둔다.
	 */
	private ConfirmOutcome approveOrder(String orderNo, String testCode) {
		Long memberId = paymentRepository.findMemberIdByOrderNo(orderNo).orElseThrow();
		memberRepository.findForUpdateByMemberId(memberId);
		Payment order = paymentRepository.findForUpdateByOrderNo(orderNo).orElseThrow();
		if (!order.isUnconfirmed()) {
			// 그사이 결제 확인 스케줄러가 확정했다
			return order.getStatus() == PaymentStatus.PAID
				? ConfirmOutcome.paid(ConfirmResponse.from(order))
				: ConfirmOutcome.failed(order.getFailureReason());
		}
		PaymentMethod method = paymentMethodRepository.findById(order.getPaymentMethodId()).orElseThrow();
		String billingKey = billingKeyEncryptor.decrypt(method.getPgBillingKey());
		String customerKey = memberRepository.findCustomerKey(memberId).orElseThrow();

		TossCheck result = charge(order, billingKey, customerKey, testCode);
		if (result.isPaid()) {
			completeOrder(order, method, result.paid());
			return ConfirmOutcome.paid(ConfirmResponse.from(order));
		}
		if (result.isFailed()) {
			discardCard(method, billingKey);
			return ConfirmOutcome.failed(failOrder(order, result.failureReason()));
		}
		return ConfirmOutcome.unknown();
	}

	/** 결제 승인 2단계 결과. response가 있으면 결제됨, failureReason이 있으면 실패, 둘 다 없으면 모름 */
	private record ConfirmOutcome(ConfirmResponse response, String failureReason) {

		static ConfirmOutcome paid(ConfirmResponse response) {
			return new ConfirmOutcome(response, null);
		}

		static ConfirmOutcome failed(String reason) {
			return new ConfirmOutcome(null, Objects.requireNonNullElse(reason, NOT_APPROVED_MESSAGE));
		}

		static ConfirmOutcome unknown() {
			return new ConfirmOutcome(null, null);
		}
	}

	/**
	 * 승인 결과를 모르는(UNCONFIRMED) 주문을 토스에 다시 조회해 확정한다. 스케줄러가 주기적으로 부른다.
	 * 결제됐으면 PAID + 이용권 생성, 결제되지 않은 것이 확실하면 FAILED + 빌링키 삭제, 그래도 모르면 그대로 둔다.
	 * 결제 승인과 같은 순서(회원 → 주문)로 잠가, 둘이 동시에 돌아도 서로를 기다리며 멈추지 않는다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void reconcile(String orderNo) {
		// 주문을 잠그기 전에 엔티티를 읽어 두면 잠근 뒤에도 예전 값을 쓰게 되므로, 회원 ID만 먼저 읽는다
		Long memberId = paymentRepository.findMemberIdByOrderNo(orderNo).orElseThrow();
		memberRepository.findForUpdateByMemberId(memberId);
		Payment order = paymentRepository.findForUpdateByOrderNo(orderNo).orElseThrow();
		if (!order.isUnconfirmed()) {
			return;
		}
		PaymentMethod method = paymentMethodRepository.findById(order.getPaymentMethodId()).orElseThrow();

		TossCheck check = checkWithToss(order, true);
		if (order.isRenewal()) {
			Subscription subscription = subscriptionRepository.findById(order.getSubscriptionId()).orElseThrow();
			if (check.isPaid()) {
				completeRenewal(order, subscription, method, check.paid());
				log.info("결과를 모르던 정기결제를 확인했다: 결제 완료, orderNo={}", orderNo);
			} else if (check.isFailed()) {
				failRenewal(order, subscription, method, check.failureReason());
				log.info("결과를 모르던 정기결제를 확인했다: 결제 안 됨, orderNo={}", orderNo);
			} else {
				warnIfLongUnconfirmed(order);
			}
			return;
		}
		if (check.isPaid()) {
			completeOrder(order, method, check.paid());
			log.info("결과를 모르던 결제를 확인했다: 결제 완료, orderNo={}", orderNo);
		} else if (check.isFailed()) {
			discardCard(method, billingKeyEncryptor.decrypt(method.getPgBillingKey()));
			order.fail(check.failureReason());
			log.info("결과를 모르던 결제를 확인했다: 결제 안 됨, orderNo={}", orderNo);
		} else {
			warnIfLongUnconfirmed(order);
		}
	}

	private void warnIfLongUnconfirmed(Payment order) {
		if (order.getUpdatedAt().isBefore(LocalDateTime.now().minus(OPERATOR_CHECK_AFTER))) {
			log.error("결제 결과를 {}분 넘게 확인하지 못했다. 토스 상점관리자에서 직접 확인해야 한다: orderNo={}",
				OPERATOR_CHECK_AFTER.toMinutes(), order.getOrderNo());
		}
	}

	/** 정기결제할 이용권 ID (스케줄러가 하나씩 renew를 부른다) */
	public List<Long> findSubscriptionIdsDueForRenewal() {
		return subscriptionRepository.findIdsDueForRenewal(SubscriptionRepository.RENEWING, LocalDate.now());
	}

	/** 해지 예약했고 이용기간이 끝난 이용권 ID (스케줄러가 하나씩 expireIfEnded를 부른다) */
	public List<Long> findSubscriptionIdsToExpire() {
		return subscriptionRepository.findIdsEndedWithStatus(SubscriptionStatus.CANCEL_SCHEDULED, LocalDate.now());
	}

	/**
	 * 정기결제 (11-10). 두 단계로 나눠 각각 커밋한다.
	 * 1. 주문을 결과 확인 필요(UNCONFIRMED) 상태로 저장한다. 결제 도중 서버가 꺼져도 주문이 남아 있어,
	 *    결제 확인 스케줄러(reconcile)가 토스에 조회해 확정한다. 다음 날 같은 결제를 또 하는 일(이중 결제)을 막는다.
	 * 2. 저장된 카드로 결제하고 결과에 따라 이용기간 연장 / 결제 실패(재시도 또는 만료) / 확인 필요로 남긴다.
	 * 두 단계 모두 결제 승인처럼 회원 행을 잠그고 READ_COMMITTED로 실행한다.
	 */
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	public void renew(Long subscriptionId) {
		TransactionTemplate transaction = readCommittedTransaction();
		String orderNo = null;
		for (int attempt = 1; ; attempt++) {
			try {
				orderNo = transaction.execute(status -> createRenewalOrder(subscriptionId));
				break;
			} catch (DataIntegrityViolationException e) {
				// 같은 순간 다른 주문이 같은 주문번호를 받았다. 결제 요청과 같이 다시 시도한다
				if (attempt == MAX_ORDER_NO_ATTEMPTS) {
					throw e;
				}
			}
		}
		if (orderNo != null) {
			String renewalOrderNo = orderNo;
			transaction.executeWithoutResult(status -> chargeRenewal(renewalOrderNo));
		}
	}

	/** 해지 예약한 이용권의 이용기간이 끝났으면 만료하고 카드(빌링키)를 지운다 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void expireIfEnded(Long subscriptionId) {
		Long memberId = subscriptionRepository.findMemberIdBySubscriptionId(subscriptionId).orElseThrow();
		memberRepository.findForUpdateByMemberId(memberId);
		Subscription subscription = subscriptionRepository.findById(subscriptionId).orElseThrow();
		if (subscription.isCancelScheduled() && subscription.getCurrentPeriodEnd().isBefore(LocalDate.now())) {
			expire(subscription);
			log.info("해지 예약한 이용권의 이용기간이 끝나 만료했다: subscriptionId={}", subscriptionId);
		}
	}

	/**
	 * 정기결제 1단계: 결제할 차례면 주문을 만들어 주문번호를 돌려준다. 아니면 null.
	 * 결과를 확인 중인 결제가 있거나, 오늘 이미 시도했으면 건너뛴다. 카드가 없으면(관리자 지급 등) 결제하지 않고 만료한다.
	 */
	private String createRenewalOrder(Long subscriptionId) {
		// 잠그기 전에 이용권 엔티티를 읽어 두면 잠근 뒤에도 예전 값을 쓰게 되므로, 회원 ID만 먼저 읽는다
		Long memberId = subscriptionRepository.findMemberIdBySubscriptionId(subscriptionId).orElseThrow();
		memberRepository.findForUpdateByMemberId(memberId);
		Subscription subscription = subscriptionRepository.findById(subscriptionId).orElseThrow();
		LocalDate today = LocalDate.now();
		if (!subscription.isRenewalDue(today)
			|| paymentRepository.existsByMemberIdAndStatus(memberId, PaymentStatus.UNCONFIRMED)
			|| paymentRepository.existsBySubscriptionIdAndCreatedAtGreaterThanEqual(subscriptionId,
				today.atStartOfDay())) {
			return null;
		}
		PaymentMethod method = findPaymentMethod(subscription.getPaymentMethodId());
		if (method == null || method.isDeleted()) {
			expire(subscription);
			log.info("자동결제할 카드가 없어 이용권을 만료했다: subscriptionId={}", subscriptionId);
			return null;
		}
		Long planId = subscription.getPendingPlanId() != null ? subscription.getPendingPlanId()
			: subscription.getPlanId();
		Plan plan = planRepository.findById(planId).orElseThrow();
		Payment order = Payment.renewal(nextOrderNo(), subscription, plan, method);
		order.markUnconfirmed();
		return paymentRepository.saveAndFlush(order).getOrderNo();
	}

	/** 정기결제 2단계: 1단계에서 만든 주문을 결제한다 */
	private void chargeRenewal(String orderNo) {
		Long memberId = paymentRepository.findMemberIdByOrderNo(orderNo).orElseThrow();
		memberRepository.findForUpdateByMemberId(memberId);
		Payment order = paymentRepository.findForUpdateByOrderNo(orderNo).orElseThrow();
		if (!order.isUnconfirmed()) {
			return; // 그사이 결제 확인 스케줄러가 확정했다
		}
		Subscription subscription = subscriptionRepository.findById(order.getSubscriptionId()).orElseThrow();
		PaymentMethod method = paymentMethodRepository.findById(order.getPaymentMethodId()).orElseThrow();
		String customerKey = memberRepository.findCustomerKey(memberId).orElseThrow();

		TossCheck result = charge(order, billingKeyEncryptor.decrypt(method.getPgBillingKey()), customerKey, null);
		if (result.isPaid()) {
			completeRenewal(order, subscription, method, result.paid());
		} else if (result.isFailed()) {
			failRenewal(order, subscription, method, result.failureReason());
		} else {
			log.warn("정기결제 결과를 모른다. 결제 확인 스케줄러가 다시 조회한다: orderNo={}", orderNo);
		}
	}

	/** 정기결제 성공: 이용기간을 늘리고(이번에 결제한 플랜으로) 주문을 결제 완료로 바꾼다 */
	private void completeRenewal(Payment order, Subscription subscription, PaymentMethod method,
		TossPayment approved) {
		subscription.renew(order.getPlanId());
		order.complete(subscription, method, approved.paymentKey(), approved.receiptUrl(), paidAt(approved));
		log.info("정기결제 완료: orderNo={}, subscriptionId={}", order.getOrderNo(), subscription.getSubscriptionId());
	}

	/**
	 * 정기결제 실패: 주문을 FAILED로 남긴다. 결제일부터 센 실패가 최대 횟수에 닿으면 만료하고, 아니면 다음 날 다시 시도한다.
	 * 재시도할 때는 카드(빌링키)를 지우지 않는다. 한도가 풀리거나 카드를 바꾸면 다음 시도에 결제될 수 있다.
	 */
	private void failRenewal(Payment order, Subscription subscription, PaymentMethod method, String reason) {
		order.fail(reason);
		paymentRepository.flush();
		if (subscription.getNextBillingDate() == null) {
			return; // 결과를 확인하는 동안 해지 예약했다. 이용기간이 끝나면 만료 처리로 끝난다
		}
		long failures = paymentRepository.countBySubscriptionIdAndStatusAndCreatedAtGreaterThanEqual(
			subscription.getSubscriptionId(), PaymentStatus.FAILED, subscription.getNextBillingDate().atStartOfDay());
		if (failures >= MAX_RENEWAL_ATTEMPTS) {
			expire(subscription);
			log.info("정기결제가 {}번 실패해 이용권을 만료했다: subscriptionId={}", failures,
				subscription.getSubscriptionId());
		} else {
			subscription.markPaymentFailed();
			log.info("정기결제 실패 ({}/{}), 다음 날 다시 시도한다: orderNo={}", failures, MAX_RENEWAL_ATTEMPTS,
				order.getOrderNo());
		}
	}

	/** 이용권 만료: 새로 결제할 때는 카드를 다시 등록하므로 이 카드(빌링키)는 더 쓰지 않는다 */
	private void expire(Subscription subscription) {
		subscription.expire();
		PaymentMethod method = findPaymentMethod(subscription.getPaymentMethodId());
		if (method != null && !method.isDeleted()) {
			discardCard(method, billingKeyEncryptor.decrypt(method.getPgBillingKey()));
		}
	}

	private TransactionTemplate readCommittedTransaction() {
		TransactionTemplate transaction = new TransactionTemplate(transactionManager);
		transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
		return transaction;
	}

	/** 결과를 다시 확인할(UNCONFIRMED) 주문번호 */
	public List<String> findUnconfirmedOrderNos() {
		return paymentRepository.findOrderNosByStatus(PaymentStatus.UNCONFIRMED);
	}

	/**
	 * 결제수단 변경 (11-8): 카드 등록창에서 받은 authKey로 새 빌링키를 발급받아, 다음 정기결제부터 새 카드로 결제한다.
	 * 결제는 하지 않는다. 예전 카드는 소프트 삭제하고 토스의 예전 빌링키도 지운다.
	 * 결제 승인과 같은 이유로 회원 행을 잠그고 READ_COMMITTED로 실행한다. 동시에 두 번 바꿔도 뒤의 요청이 앞의 요청이
	 * 연결한 카드를 보고 지우므로, 쓰지 않는 카드가 남지 않는다.
	 * 토스의 예전 빌링키는 커밋한 뒤에 지운다(discardCard). 커밋이 실패하면 예전 카드를 그대로 쓰고, 새로 발급한 빌링키를 지운다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public PaymentMethodSummary changePaymentMethod(Long memberId, PaymentMethodChangeRequest request) {
		Subscription subscription = lockSubscriptionInUse(memberId);
		// 이용권이 있으면 결제할 때 만들었으므로 있다. 관리자가 준 이용권이면 없을 수 있어 새로 만든다
		String customerKey = getOrCreateCustomerKey(memberId);

		TossBilling billing;
		try {
			billing = tossPaymentsClient.issueBillingKey(request.authKey(), customerKey);
		} catch (TossPaymentsException e) {
			// 결과를 모르는 경우(타임아웃)도 실패로 본다. 결제하지 않으므로 돈은 나가지 않는다
			throw new BusinessException(ErrorCode.CARD_REGISTRATION_FAILED, e.getMessage());
		}
		deleteBillingKeyIfRolledBack(billing.billingKey());
		PaymentMethod newMethod = paymentMethodRepository.save(registerCard(memberId, billing));
		PaymentMethod oldMethod = findPaymentMethod(subscription.getPaymentMethodId());
		subscription.changePaymentMethod(newMethod.getPaymentMethodId());
		if (oldMethod != null) {
			discardCard(oldMethod, billingKeyEncryptor.decrypt(oldMethod.getPgBillingKey()));
		}
		return PaymentMethodSummary.from(newMethod);
	}

	/**
	 * 자동결제 해지 예약 (11-7). 이용기간 끝까지 이용하고 다음 결제일에는 결제하지 않는다. 환불은 없다.
	 * 이미 해지 예약 상태면 바꾸지 않는다 (여러 번 보내도 결과가 같다).
	 * 카드(빌링키)는 지우지 않는다. 종료일 전에 해지 예약을 취소하면 그 카드로 다시 결제하기 때문이다.
	 * 정기결제와 겹쳐도 해지했는데 결제되는 일이 없도록, 결제 승인처럼 회원 행을 잠그고 READ_COMMITTED로 실행한다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MySubscriptionResponse scheduleCancel(Long memberId) {
		Subscription subscription = lockSubscriptionInUse(memberId);
		subscription.scheduleCancel();
		return toResponse(subscription, memberId);
	}

	/** 해지 예약 취소 (11-7). 자동결제를 다시 켠다. 이미 해지 예약이 아니면 바꾸지 않는다. 이용기간이 끝났으면 404다 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MySubscriptionResponse resume(Long memberId) {
		Subscription subscription = lockSubscriptionInUse(memberId);
		subscription.resume();
		return toResponse(subscription, memberId);
	}

	/**
	 * 플랜 변경 (11-6). 다음 결제일부터 바뀔 플랜을 예약한다. 차액은 받거나 돌려주지 않고, 결제 주기는 그대로다.
	 * 현재 플랜을 고르면 예약을 지운다 (여러 번 보내도 결과가 같다). 해지 예약 중이면 다음 결제가 없어 바꿀 수 없다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MySubscriptionResponse changePlan(Long memberId, PlanChangeRequest request) {
		Subscription subscription = lockSubscriptionInUse(memberId);
		Plan plan = getPayablePlan(request.planId());
		if (subscription.isCancelScheduled()) {
			throw new BusinessException(ErrorCode.SUBSCRIPTION_CANCEL_SCHEDULED);
		}
		subscription.changePlan(plan.getPlanId());
		return toResponse(subscription, memberId);
	}

	/**
	 * 관리자 기업회원 관리(15-3)의 자동결제 변경. false(갱신 중단)는 해지 예약, true(정상)는 해지 예약 취소와 같다.
	 * 회원 기능과 달리 요청한 사람이 아니라 대상 회원의 이용권을 바꾸므로 기업회원 검사만 빼고, 같은 순서로 잠그고 검사한다.
	 *
	 * @throws BusinessException SUBSCRIPTION_NOT_FOUND(이용 중 이용권 없음), PAYMENT_RESULT_PENDING(결과 확인 중인 결제)
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void changeAutoRenewByAdmin(Long memberId, boolean autoRenew) {
		Subscription subscription = lockInUse(memberId);
		if (autoRenew) {
			subscription.resume();
		} else {
			subscription.scheduleCancel();
		}
	}

	/**
	 * 회원 탈퇴(10-6)에서 탈퇴 서비스가 READ_COMMITTED 트랜잭션 맨 앞에서 부른다. 탈퇴 트랜잭션에 참여하므로 탈퇴가 롤백되면
	 * 같이 취소되고, 여기서 격리 수준을 정해도 적용되지 않는다(그래서 탈퇴 쪽이 READ_COMMITTED다).
	 * 이용 중인 이용권은 남은 기간과 상관없이 바로 만료한다(환불 없음). 자동결제가 꺼져 정기결제와 요금 미납 재시도가 모두 멈춘다.
	 * 회원의 카드는 모두 지우고, 토스 빌링키는 탈퇴가 커밋된 뒤에 지운다(discardCard). 이용권이 없으면 카드만 정리한다.
	 * 결제 기록(Payment)은 5년 보관이라 그대로 둔다.
	 * 결과를 확인 중인 결제가 있으면 409 PAYMENT_RESULT_PENDING. 나중에 결제가 확인되면 만료한 이용권이 다시 살아나거나
	 * 탈퇴한 회원에게 이용권이 새로 생기기 때문이다. 정기결제와 같은 순서로 회원 행을 먼저 잠근다.
	 */
	@Transactional
	public void cancelForWithdrawal(Long memberId) {
		memberRepository.findForUpdateByMemberId(memberId);
		validateNoUnconfirmedPayment(memberId);
		subscriptionRepository.findInUse(memberId, LocalDate.now()).ifPresent(Subscription::expire);
		paymentMethodRepository.findByMemberIdAndDeletedAtIsNull(memberId)
			.forEach(method -> discardCard(method, billingKeyEncryptor.decrypt(method.getPgBillingKey())));
	}

	/** 이용 중인 이용권이 없으면 null을 돌려준다. 최근 결제 내역에는 결제 완료(PAID) 건만 보여 준다. */
	public MySubscriptionResponse getMySubscription(Long memberId) {
		return subscriptionRepository.findInUse(memberId, LocalDate.now())
			.map(subscription -> toResponse(subscription, memberId))
			.orElse(null);
	}

	/**
	 * 기업회원 확인 → 회원 행 잠금 → 결과 확인 중인 결제 없음 확인 → 이용 중인 이용권 조회.
	 * 이용권을 바꾸는 기능(해지·해지 취소·플랜 변경·카드 변경)이 맨 앞에서 부른다.
	 * 정기결제는 주문을 저장(UNCONFIRMED)한 뒤 결제하므로, 그 사이나 결과를 모르는 동안 바꾸면 이미 만든 주문과 어긋난다
	 * (해지했는데 결제됨, 바꾸기 전 플랜·카드로 결제됨). 그래서 결과가 정해질 때까지 409 PAYMENT_RESULT_PENDING으로 막는다.
	 */
	private Subscription lockSubscriptionInUse(Long memberId) {
		companyMemberValidator.validate(memberId);
		return lockInUse(memberId);
	}

	/** 회원 행 잠금 → 결과 확인 중인 결제 없음 확인 → 이용 중인 이용권 조회 (lockSubscriptionInUse에서 기업회원 검사를 뺀 것) */
	private Subscription lockInUse(Long memberId) {
		memberRepository.findForUpdateByMemberId(memberId);
		validateNoUnconfirmedPayment(memberId);
		return subscriptionRepository.findInUse(memberId, LocalDate.now())
			.orElseThrow(() -> new BusinessException(ErrorCode.SUBSCRIPTION_NOT_FOUND));
	}

	private MySubscriptionResponse toResponse(Subscription subscription, Long memberId) {
		return MySubscriptionResponse.of(
			subscription,
			planRepository.findById(subscription.getPlanId()).orElseThrow(),
			subscription.getPendingPlanId() == null ? null
				: planRepository.findById(subscription.getPendingPlanId()).orElseThrow(),
			findPaymentMethod(subscription.getPaymentMethodId()),
			memberRepository.findCustomerKey(memberId).orElse(null),
			paymentRepository.findTop5ByMemberIdAndStatusOrderByPaymentIdDesc(memberId, PaymentStatus.PAID));
	}

	/**
	 * 이용 중인 이용권이 있는지. 업체 등록처럼 이용권이 있어야 쓸 수 있는 기능에서 확인한다.
	 * 정기결제 재시도 중(PAYMENT_FAILED)에도 이용 중이고, 해지 예약은 종료일 당일까지 이용 중이다 (SubscriptionRepository.findInUse)
	 */
	public boolean hasSubscriptionInUse(Long memberId) {
		return subscriptionRepository.findInUse(memberId, LocalDate.now()).isPresent();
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

	/**
	 * 빌링키로 주문 금액을 결제하고 결과를 정한다 (첫 결제·정기결제 공용). 카드나 주문 상태는 바꾸지 않는다.
	 * 토스가 거절하면 결제 안 됨, 타임아웃·토스 서버 오류로 결과를 모르면 주문번호로 결제를 조회해 정한다.
	 */
	private TossCheck charge(Payment order, String billingKey, String customerKey, String testCode) {
		try {
			return TossCheck.paid(tossPaymentsClient.approveBilling(billingKey, customerKey, order.getAmount(),
				order.getOrderNo(), orderName(order), testCode));
		} catch (TossPaymentsException e) {
			if (!e.isResultUnknown()) {
				return TossCheck.failed(Objects.requireNonNullElse(e.getMessage(), NOT_APPROVED_MESSAGE));
			}
		}
		// 방금 승인을 보냈으므로 "결제 없음"은 아직 처리 중이라서일 수 있다. 여기서는 실패로 보지 않는다
		return checkWithToss(order, false);
	}

	/**
	 * 주문번호로 토스 결제를 조회해 결과를 정한다.
	 * DONE이고 금액이 같으면 결제됨, ABORTED·EXPIRED·CANCELED면 결제 안 됨, 나머지는 모름.
	 * 결제가 없으면(404) 승인 요청이 토스에 닿지 않았거나 아직 처리 중이다. 결과를 모르게 된 뒤 10분이 지나도 없을 때만 결제 안 됨으로 본다.
	 *
	 * @param afterWaiting 다시 조회하는 것인지 (reconcile). 이때 주문의 updatedAt은 UNCONFIRMED가 된 시각이다
	 */
	private TossCheck checkWithToss(Payment order, boolean afterWaiting) {
		Optional<TossPayment> found;
		try {
			found = tossPaymentsClient.findPaymentByOrderId(order.getOrderNo());
		} catch (TossPaymentsException e) {
			log.warn("결제 결과를 조회하지 못했다: orderNo={}", order.getOrderNo(), e);
			return TossCheck.unknown();
		}
		if (found.isEmpty()) {
			boolean waitedEnough = afterWaiting
				&& order.getUpdatedAt().isBefore(LocalDateTime.now().minus(NOT_FOUND_FAIL_AFTER));
			return waitedEnough ? TossCheck.failed(NOT_APPROVED_MESSAGE) : TossCheck.unknown();
		}
		TossPayment payment = found.get();
		if (payment.isDone()) {
			if (order.getAmount().equals(payment.totalAmount())) {
				return TossCheck.paid(payment);
			}
			log.error("토스 결제 금액이 주문 금액과 다르다. 토스 상점관리자에서 직접 확인해야 한다: orderNo={}, 주문={}, 토스={}",
				order.getOrderNo(), order.getAmount(), payment.totalAmount());
			return TossCheck.unknown();
		}
		if (NOT_APPROVED_STATUSES.contains(payment.status())) {
			return TossCheck.failed(NOT_APPROVED_MESSAGE);
		}
		return TossCheck.unknown();
	}

	/** 결제 성공: 이용권을 만들고 주문을 결제 완료로 바꾼다. 이용 기간은 토스 승인일부터 센다 */
	private void completeOrder(Payment order, PaymentMethod method, TossPayment approved) {
		LocalDateTime paidAt = paidAt(approved);
		Subscription subscription = subscriptionRepository.save(Subscription.startPaid(order.getMemberId(),
			order.getPlanId(), order.getBillingCycle(), paidAt.toLocalDate(), method.getPaymentMethodId()));
		order.complete(subscription, method, approved.paymentKey(), approved.receiptUrl(), paidAt);
	}

	/**
	 * 더 쓰지 않는 카드: 카드는 소프트 삭제하고, 토스의 빌링키는 DB 커밋 뒤에 지운다.
	 * 커밋 전에 지웠다가 커밋이 실패하면 DB에 남은 카드가 지워진 빌링키를 가리키게 되어 다음 결제가 실패한다.
	 */
	private void discardCard(PaymentMethod method, String billingKey) {
		method.delete();
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			deleteBillingKeyQuietly(billingKey);
			return;
		}
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				deleteBillingKeyQuietly(billingKey);
			}
		});
	}

	/** 새로 발급한 빌링키를 저장하기 전에 부른다. 저장하지 못하고 롤백되면 쓸 곳이 없으므로 토스에서 지운다 */
	private void deleteBillingKeyIfRolledBack(String billingKey) {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int status) {
				if (status == STATUS_ROLLED_BACK) {
					deleteBillingKeyQuietly(billingKey);
				}
			}
		});
	}

	/**
	 * 탈퇴한 회원은 결제할 수 없다. 탈퇴해도 Access Token은 만료(최대 30분)까지 유효해서, 그 사이에 열어 둔 주문을 승인하면
	 * 결제되기 때문이다. 결제 승인에서는 회원 행을 잠근 뒤 확인하므로, 탈퇴(회원 행을 먼저 잠근다)와 겹쳐도 탈퇴가 끝난 상태를 본다.
	 */
	private static void validateNotWithdrawn(Member member) {
		if (member.getStatus() == MemberStatus.WITHDRAWN) {
			throw new BusinessException(ErrorCode.MEMBER_WITHDRAWN);
		}
	}

	private void validateNoUnconfirmedPayment(Long memberId) {
		if (paymentRepository.existsByMemberIdAndStatus(memberId, PaymentStatus.UNCONFIRMED)) {
			throw new BusinessException(ErrorCode.PAYMENT_RESULT_PENDING);
		}
	}

	/** 토스 조회 결과. paid가 있으면 결제됨, failureReason이 있으면 결제 안 됨, 둘 다 없으면 모름 */
	private record TossCheck(TossPayment paid, String failureReason) {

		static TossCheck paid(TossPayment payment) {
			return new TossCheck(payment, null);
		}

		static TossCheck failed(String reason) {
			return new TossCheck(null, reason);
		}

		static TossCheck unknown() {
			return new TossCheck(null, null);
		}

		boolean isPaid() {
			return paid != null;
		}

		boolean isFailed() {
			return failureReason != null;
		}
	}

	private void deleteBillingKeyQuietly(String billingKey) {
		try {
			tossPaymentsClient.deleteBillingKey(billingKey);
		} catch (TossPaymentsException e) {
			log.warn("쓰지 않는 빌링키를 지우지 못했다 (결제에는 영향 없음)", e);
		}
	}

	/** 주문을 실패로 바꾸고 사유를 돌려준다 */
	private static String failOrder(Payment order, String reason) {
		order.fail(reason);
		return reason;
	}

	/** 카드 정보는 빌링키 발급 응답에서 가져온다. 결제 승인 전에 저장해야 결과를 모를 때도 빌링키를 남길 수 있다 */
	private PaymentMethod registerCard(Long memberId, TossBilling billing) {
		TossCard card = billing.card();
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
