package com.example.packhub.domain.subscription.service;

import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;

/**
 * 결제(빌링키 발급·결제 승인) 실패. 메시지는 사용자에게 보여 줄 안내 문구다 (대부분 토스가 준 문구).
 * 결제 승인은 주문을 FAILED로 바꾼 트랜잭션을 커밋한 뒤 이 예외를 던진다.
 */
public class PaymentFailedException extends BusinessException {

	public PaymentFailedException(String message) {
		super(ErrorCode.PAYMENT_FAILED, message);
	}
}
