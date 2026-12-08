package com.example.packhub.domain.subscription.service;

import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;

/**
 * 결제(빌링키 발급·결제 승인) 실패. 메시지는 사용자에게 보여 줄 안내 문구다 (대부분 토스가 준 문구).
 * 결제 승인 트랜잭션은 이 예외에서 롤백하지 않는다. 주문을 FAILED로 바꾼 것을 남기기 위해서다.
 */
public class PaymentFailedException extends BusinessException {

	public PaymentFailedException(String message) {
		super(ErrorCode.PAYMENT_FAILED, message);
	}
}
