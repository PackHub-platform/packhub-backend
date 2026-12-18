package com.example.packhub.domain.subscription.dto;

import jakarta.validation.constraints.NotNull;

/**
 * @param planId 다음 결제일부터 쓸 플랜. 현재 플랜이면 변경 예약을 취소한다
 */
public record PlanChangeRequest(
	@NotNull Long planId
) {
}
