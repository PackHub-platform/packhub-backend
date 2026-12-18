package com.example.packhub.domain.subscription.service;

import com.example.packhub.domain.subscription.dto.PaymentPageResponse;
import com.example.packhub.domain.subscription.dto.PaymentResponse;
import com.example.packhub.domain.subscription.dto.PaymentSearchRequest;
import com.example.packhub.domain.subscription.entity.Payment;
import com.example.packhub.domain.subscription.entity.PaymentStatus;
import com.example.packhub.domain.subscription.repository.PaymentRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

/**
 * 결제 내역 목록·상세 (11-9). 상세는 결제 승인 뒤 주문 상태를 확인하는 데도 쓴다.
 * SubscriptionService.reconcile을 부르기 때문에 따로 둔다. 같은 클래스 안에서 부르면 @Transactional이 적용되지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentHistoryService {

	private final PaymentRepository paymentRepository;
	private final SubscriptionService subscriptionService;

	/** 내 결제 내역. 카드 등록창만 열고 닫아도 생기는 결제 대기(PENDING) 주문은 보여 주지 않는다 */
	public PaymentPageResponse getPayments(Long memberId, PaymentSearchRequest request) {
		Page<Payment> page = paymentRepository.findByMemberIdAndStatusNotOrderByPaymentIdDesc(memberId,
			PaymentStatus.PENDING, PageRequest.of(request.page() - 1, request.size()));
		return PaymentPageResponse.of(page, page.getContent().stream().map(PaymentResponse::from).toList());
	}

	/**
	 * 내 주문 한 건. 상태와 관계없이 보여 준다 (결제 대기 포함).
	 * 결과를 모르는(UNCONFIRMED) 주문이면 토스에 한 번 다시 조회해 확정한 뒤 최신 상태를 준다.
	 */
	public PaymentResponse getPayment(Long memberId, String orderNo) {
		// 주문 엔티티는 reconcile 뒤에 읽는다. 요청 동안 엔티티가 캐시되므로(open-in-view) 먼저 읽어 두면
		// reconcile이 잠근 뒤에도 예전 상태를 보고 이미 확정된 주문을 다시 처리할 수 있다
		if (paymentRepository.existsByOrderNoAndMemberIdAndStatus(orderNo, memberId, PaymentStatus.UNCONFIRMED)) {
			try {
				subscriptionService.reconcile(orderNo);
			} catch (RuntimeException e) {
				// 확인하지 못해도 조회는 실패시키지 않는다. 스케줄러가 다시 확인한다
				log.error("결과를 모르는 결제를 확인하다 오류가 났다: orderNo={}", orderNo, e);
			}
		}
		return paymentRepository.findByOrderNoAndMemberId(orderNo, memberId)
			.map(PaymentResponse::from)
			.orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
	}
}
