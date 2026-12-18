package com.example.packhub.domain.subscription.controller;

import com.example.packhub.domain.subscription.dto.ConfirmRequest;
import com.example.packhub.domain.subscription.dto.ConfirmResponse;
import com.example.packhub.domain.subscription.dto.MySubscriptionResponse;
import com.example.packhub.domain.subscription.dto.MySubscriptionResponse.PaymentMethodSummary;
import com.example.packhub.domain.subscription.dto.PaymentMethodChangeRequest;
import com.example.packhub.domain.subscription.dto.PlanChangeRequest;
import com.example.packhub.domain.subscription.dto.OrderRequest;
import com.example.packhub.domain.subscription.dto.OrderResponse;
import com.example.packhub.domain.subscription.dto.PaymentPageResponse;
import com.example.packhub.domain.subscription.dto.PaymentResponse;
import com.example.packhub.domain.subscription.dto.PaymentSearchRequest;
import com.example.packhub.domain.subscription.service.PaymentHistoryService;
import com.example.packhub.domain.subscription.service.SubscriptionService;
import com.example.packhub.global.common.ApiResponse;
import com.example.packhub.global.security.CurrentMember;
import com.example.packhub.global.toss.TossPaymentsClient;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 로그인한 회원(@CurrentMember) 기준으로 동작한다. 기업회원·사업자 인증 검사는 서비스에서 한다.
 */
@Tag(name = "이용권·결제")
@RestController
@RequestMapping("/api/v1/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

	private final SubscriptionService subscriptionService;
	private final PaymentHistoryService paymentHistoryService;

	@Operation(summary = "이용권 결제 요청 (11-2)",
		description = "결제 대기(PENDING) 주문을 저장하고 주문번호·금액과 토스 카드 등록창에 쓸 customerKey를 돌려준다. "
			+ "결과를 확인하고 있는 결제(UNCONFIRMED)가 있으면 409 PAYMENT_RESULT_PENDING. 탈퇴한 회원은 403 MEMBER_WITHDRAWN.")
	@PostMapping
	public ApiResponse<OrderResponse> createOrder(@CurrentMember Long memberId,
		@Valid @RequestBody OrderRequest request) {
		return ApiResponse.ok(subscriptionService.createOrder(memberId, request));
	}

	@Operation(summary = "결제 승인 처리 (11-4)",
		description = "토스 카드 등록창이 돌려준 authKey로 빌링키를 발급받고, 저장된 주문 금액으로 첫 결제를 승인한다. "
			+ "실패하면 주문은 FAILED로 남고 400 PAYMENT_FAILED(메시지는 토스 안내 문구)를 준다. "
			+ "승인 결과를 확인하지 못하면 주문은 UNCONFIRMED로 남고 503 PAYMENT_RESULT_UNKNOWN을 준다. "
			+ "이때는 결제 상세(GET /payments/{orderNo})로 상태를 확인한다. 서버도 1분마다 다시 확인해 PAID·FAILED로 확정한다. "
			+ "결과를 확인하고 있는 결제가 있으면 409 PAYMENT_RESULT_PENDING. 탈퇴한 회원은 403 MEMBER_WITHDRAWN. "
			+ "결제 요청 후 30분이 지난 주문은 400 ORDER_EXPIRED (처음부터 다시 결제).")
	@PostMapping("/confirm")
	public ApiResponse<ConfirmResponse> confirm(@CurrentMember Long memberId,
		@Valid @RequestBody ConfirmRequest request,
		@Parameter(description = "로컬·개발 서버에서 토스 에러를 재현할 에러 코드 (예: REJECT_CARD_PAYMENT). "
			+ "토스 결제 승인 호출에 그대로 붙인다. 운영 서버에서는 무시한다.")
		@RequestHeader(value = TossPaymentsClient.TEST_CODE, required = false) String testCode) {
		return ApiResponse.ok(subscriptionService.confirm(memberId, request, testCode));
	}

	@Operation(summary = "현재 이용권 조회 (11-5)", description = "이용 중인 이용권이 없으면 data가 없다. "
		+ "customerKey는 결제수단 변경(11-8) 때 토스 카드 등록창을 여는 데 쓴다. "
			+ "status: ACTIVE(이용 중), CANCEL_SCHEDULED(해지 예약, 종료일까지 이용), "
			+ "PAYMENT_FAILED(정기결제 실패로 재시도 중, 이용 가능 = 요금 미납). 정기결제는 매일 오전 10시에 하고, "
			+ "실패하면 하루 간격으로 3번 더 시도한 뒤 만료한다.")
	@GetMapping("/me")
	public ApiResponse<MySubscriptionResponse> getMySubscription(@CurrentMember Long memberId) {
		return ApiResponse.ok(subscriptionService.getMySubscription(memberId));
	}

	@Operation(summary = "플랜 변경 (11-6)",
		description = "기업회원만. 다음 결제일부터 바뀔 플랜을 예약한다. 지금 이용기간은 기존 플랜 그대로이고 차액은 없다. "
			+ "결제 주기(월간·연간)는 바뀌지 않는다. 현재 플랜을 보내면 변경 예약이 취소된다. "
			+ "응답은 현재 이용권 조회(/me)와 같고, pendingPlan(바뀔 플랜)과 nextBillingAmount(바뀔 플랜 가격)에 반영된다. "
			+ "없는 플랜 404 PLAN_NOT_FOUND, 파트너(상담) 플랜 400 CONSULT_ONLY_PLAN, "
			+ "이용권이 없으면 404 SUBSCRIPTION_NOT_FOUND, 해지 예약 중이면 409 SUBSCRIPTION_CANCEL_SCHEDULED. 정기결제 결과를 확인하는 중이면 409 PAYMENT_RESULT_PENDING(잠시 뒤 다시 시도).")
	@PutMapping("/me/plan")
	public ApiResponse<MySubscriptionResponse> changePlan(@CurrentMember Long memberId,
		@Valid @RequestBody PlanChangeRequest request) {
		return ApiResponse.ok(subscriptionService.changePlan(memberId, request));
	}

	@Operation(summary = "자동결제 해지 예약 (11-7)",
		description = "기업회원만. 이용기간 끝(currentPeriodEnd)까지 이용하고 다음 결제일에는 결제하지 않는다. 환불은 없다. "
			+ "status는 CANCEL_SCHEDULED, autoRenew는 false, nextBillingDate는 null이 된다. "
			+ "이미 해지 예약 상태여도 200. 응답은 현재 이용권 조회(/me)와 같다. "
			+ "이용 중인 이용권이 없으면 404 SUBSCRIPTION_NOT_FOUND. 정기결제 결과를 확인하는 중이면 409 PAYMENT_RESULT_PENDING(잠시 뒤 다시 시도).")
	@PutMapping("/me/cancellation")
	public ApiResponse<MySubscriptionResponse> scheduleCancel(@CurrentMember Long memberId) {
		return ApiResponse.ok(subscriptionService.scheduleCancel(memberId));
	}

	@Operation(summary = "해지 예약 취소 (11-7)",
		description = "기업회원만. 자동결제를 다시 켠다: status ACTIVE, autoRenew true, nextBillingDate는 이용기간 끝 다음 날. "
			+ "해지 예약 상태가 아니어도 200. 응답은 현재 이용권 조회(/me)와 같다. "
			+ "이용기간이 이미 끝났으면 404 SUBSCRIPTION_NOT_FOUND (새로 결제해야 한다). 정기결제 결과를 확인하는 중이면 409 PAYMENT_RESULT_PENDING(잠시 뒤 다시 시도).")
	@DeleteMapping("/me/cancellation")
	public ApiResponse<MySubscriptionResponse> resume(@CurrentMember Long memberId) {
		return ApiResponse.ok(subscriptionService.resume(memberId));
	}

	@Operation(summary = "결제수단 변경 (11-8)",
		description = "기업회원만. 현재 이용권 조회(/me)의 customerKey로 토스 카드 등록창(requestBillingAuth)을 열고, "
			+ "돌려받은 authKey를 보낸다. 결제는 하지 않고 다음 정기결제부터 새 카드로 결제한다. 예전 카드는 삭제된다. "
			+ "이용 중인 이용권이 없으면 404 SUBSCRIPTION_NOT_FOUND, "
			+ "토스가 카드 등록을 거절하거나 응답하지 않으면 400 CARD_REGISTRATION_FAILED(메시지는 토스 안내 문구, 기존 카드 유지). 정기결제 결과를 확인하는 중이면 409 PAYMENT_RESULT_PENDING(잠시 뒤 다시 시도).")
	@PutMapping("/me/payment-method")
	public ApiResponse<PaymentMethodSummary> changePaymentMethod(@CurrentMember Long memberId,
		@Valid @RequestBody PaymentMethodChangeRequest request) {
		return ApiResponse.ok(subscriptionService.changePaymentMethod(memberId, request));
	}

	@Operation(summary = "결제 내역 목록 (11-9)",
		description = "내 결제 내역을 최근 순으로 준다. 결제 대기(PENDING) 주문은 빠진다. page는 1부터 시작한다.")
	@GetMapping("/payments")
	public ApiResponse<PaymentPageResponse> getPayments(@CurrentMember Long memberId,
		@ParameterObject @Valid @ModelAttribute PaymentSearchRequest request) {
		return ApiResponse.ok(paymentHistoryService.getPayments(memberId, request));
	}

	@Operation(summary = "결제 상세·주문 상태 조회 (11-9)",
		description = "내 주문 한 건을 상태와 관계없이 준다. 결과를 확인하고 있는(UNCONFIRMED) 주문이면 토스에 다시 확인한 뒤 "
			+ "최신 상태를 준다 (토스가 응답하지 않으면 최대 1분쯤 걸릴 수 있다). 없거나 다른 회원의 주문이면 404 ORDER_NOT_FOUND.")
	@GetMapping("/payments/{orderNo}")
	public ApiResponse<PaymentResponse> getPayment(@CurrentMember Long memberId, @PathVariable String orderNo) {
		return ApiResponse.ok(paymentHistoryService.getPayment(memberId, orderNo));
	}
}
