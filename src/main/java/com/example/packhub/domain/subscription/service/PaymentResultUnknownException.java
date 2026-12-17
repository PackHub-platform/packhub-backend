package com.example.packhub.domain.subscription.service;

import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;

/**
 * 결제 승인 결과를 확인하지 못했다 (503 PAYMENT_RESULT_UNKNOWN). 주문은 UNCONFIRMED로 남고 스케줄러가 다시 조회해 확정한다.
 * 결제 승인 트랜잭션은 이 예외에서 롤백하지 않는다. UNCONFIRMED 주문과 저장한 카드(빌링키)를 남기기 위해서다.
 */
public class PaymentResultUnknownException extends BusinessException {

	public PaymentResultUnknownException() {
		super(ErrorCode.PAYMENT_RESULT_UNKNOWN);
	}
}
