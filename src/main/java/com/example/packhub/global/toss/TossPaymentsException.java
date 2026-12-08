package com.example.packhub.global.toss;

import lombok.Getter;

/**
 * 토스 API 호출 실패.
 * resultUnknown이 true면 타임아웃·토스 서버 오류(5xx)라서 토스에서 처리됐는지 알 수 없다. 결제 승인이라면 주문번호로 다시 조회해 확인해야 한다.
 */
@Getter
public class TossPaymentsException extends RuntimeException {

	/** 토스 에러 코드 (예: REJECT_CARD_COMPANY). 응답을 받지 못했으면 null */
	private final String code;
	private final boolean resultUnknown;

	private TossPaymentsException(String code, String message, boolean resultUnknown, Throwable cause) {
		super(message, cause);
		this.code = code;
		this.resultUnknown = resultUnknown;
	}

	/** 토스가 요청을 거절했다 (4xx). 메시지는 토스가 준 한국어 안내 문구다 */
	public static TossPaymentsException rejected(String code, String message, Throwable cause) {
		return new TossPaymentsException(code, message, false, cause);
	}

	public static TossPaymentsException unknown(String code, String message, Throwable cause) {
		return new TossPaymentsException(code, message, true, cause);
	}
}
