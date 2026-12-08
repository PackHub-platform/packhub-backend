package com.example.packhub.global.toss.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.OffsetDateTime;

/**
 * 결제 승인·조회 응답(Payment 객체) 중 쓰는 것만.
 *
 * @param paymentKey  결제 키. 최대 200자의 불투명한 값
 * @param status      결제 상태. 승인 완료는 DONE
 * @param totalAmount 총 결제 금액
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TossPayment(
	String paymentKey,
	String orderId,
	String status,
	Long totalAmount,
	OffsetDateTime approvedAt,
	TossCard card,
	Receipt receipt
) {

	public boolean isDone() {
		return "DONE".equals(status);
	}

	public String receiptUrl() {
		return receipt == null ? null : receipt.url();
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Receipt(String url) {
	}
}
