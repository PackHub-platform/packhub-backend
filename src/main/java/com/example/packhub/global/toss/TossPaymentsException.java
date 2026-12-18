package com.example.packhub.global.toss;

import lombok.Getter;

/**
 * 토스 API 호출 실패.
 * resultUnknown이 true면 타임아웃·토스 서버 오류(5xx)라서 토스에서 처리됐는지 알 수 없다. 결제 승인이라면 주문번호로 다시 조회해 확인해야 한다.
 * Spring 예외는 메시지에 요청 주소(빌링키 포함)가 들어 있어 원인(cause)으로 붙이지 않는다. 이 예외를 로그에 남겨도 빌링키가 나오지 않게 하기 위해서다.
 */
@Getter
public class TossPaymentsException extends RuntimeException {

	/** 토스 에러 코드 (예: REJECT_CARD_COMPANY). 응답을 받지 못했으면 null */
	private final String code;
	private final boolean resultUnknown;
	/** 토스 응답의 HTTP 상태 코드. 응답을 받지 못했으면 null */
	private final Integer httpStatus;

	private TossPaymentsException(String code, String message, boolean resultUnknown, Integer httpStatus,
		Throwable cause) {
		super(message, cause);
		this.code = code;
		this.resultUnknown = resultUnknown;
		this.httpStatus = httpStatus;
	}

	/** 토스가 요청을 거절했다 (4xx). 메시지는 토스가 준 한국어 안내 문구다 */
	public static TossPaymentsException rejected(String code, String message, int httpStatus) {
		return new TossPaymentsException(code, message, false, httpStatus, null);
	}

	/** 토스 응답을 받았지만 처리됐는지 알 수 없다 (5xx, 같은 멱등 요청이 처리 중) */
	public static TossPaymentsException unknown(String code, String message, int httpStatus) {
		return new TossPaymentsException(code, message, true, httpStatus, null);
	}

	/** 응답을 받지 못했다 (타임아웃·네트워크). cause에는 요청 주소가 없는 원인(예: SocketTimeoutException)만 넘긴다 */
	public static TossPaymentsException noResponse(String message, Throwable cause) {
		return new TossPaymentsException(null, message, true, null, cause);
	}
}
