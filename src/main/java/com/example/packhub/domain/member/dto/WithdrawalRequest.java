package com.example.packhub.domain.member.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/** 회원 탈퇴 (10-6). 되돌릴 수 없어서 현재 비밀번호로 본인을 한 번 더 확인한다 */
public record WithdrawalRequest(
	@Schema(description = "지금 비밀번호", example = "myPass123!") @NotBlank String password
) {
}
