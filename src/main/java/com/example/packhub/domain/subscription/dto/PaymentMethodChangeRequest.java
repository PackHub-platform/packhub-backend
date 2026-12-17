package com.example.packhub.domain.subscription.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param authKey 토스 카드 등록창(requestBillingAuth)이 successUrl 쿼리로 돌려준 일회성 인증 키 (토스 기준 최대 300자)
 */
public record PaymentMethodChangeRequest(
	@NotBlank @Size(max = 300) String authKey
) {
}
