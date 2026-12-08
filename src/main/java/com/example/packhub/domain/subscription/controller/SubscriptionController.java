package com.example.packhub.domain.subscription.controller;

import com.example.packhub.domain.subscription.dto.ConfirmRequest;
import com.example.packhub.domain.subscription.dto.ConfirmResponse;
import com.example.packhub.domain.subscription.dto.MySubscriptionResponse;
import com.example.packhub.domain.subscription.dto.OrderRequest;
import com.example.packhub.domain.subscription.dto.OrderResponse;
import com.example.packhub.domain.subscription.service.SubscriptionService;
import com.example.packhub.global.common.ApiResponse;
import com.example.packhub.global.security.CurrentMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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

	@Operation(summary = "이용권 결제 요청 (11-2)",
		description = "결제 대기(PENDING) 주문을 저장하고 주문번호·금액과 토스 카드 등록창에 쓸 customerKey를 돌려준다.")
	@PostMapping
	public ApiResponse<OrderResponse> createOrder(@CurrentMember Long memberId,
		@Valid @RequestBody OrderRequest request) {
		return ApiResponse.ok(subscriptionService.createOrder(memberId, request));
	}

	@Operation(summary = "결제 승인 처리 (11-4)",
		description = "토스 카드 등록창이 돌려준 authKey로 빌링키를 발급받고, 저장된 주문 금액으로 첫 결제를 승인한다. "
			+ "실패하면 주문은 FAILED로 남고 400 PAYMENT_FAILED(메시지는 토스 안내 문구)를 준다.")
	@PostMapping("/confirm")
	public ApiResponse<ConfirmResponse> confirm(@CurrentMember Long memberId,
		@Valid @RequestBody ConfirmRequest request) {
		return ApiResponse.ok(subscriptionService.confirm(memberId, request));
	}

	@Operation(summary = "현재 이용권 조회 (11-5)", description = "이용 중인 이용권이 없으면 data가 없다.")
	@GetMapping("/me")
	public ApiResponse<MySubscriptionResponse> getMySubscription(@CurrentMember Long memberId) {
		return ApiResponse.ok(subscriptionService.getMySubscription(memberId));
	}
}
