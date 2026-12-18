package com.example.packhub.domain.subscription.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * @param authKey 토스 카드 등록창(requestBillingAuth)이 successUrl 쿼리로 돌려준 일회성 인증 키 (토스 기준 최대 300자)
 */
public record ConfirmRequest(
	@NotNull @Pattern(regexp = "PH-\\d{8}-\\d{6}", message = "주문번호 형식이 올바르지 않습니다.") String orderNo,
	@NotBlank @Size(max = 300) String authKey
) {
}
