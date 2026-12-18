package com.example.packhub.domain.member.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 새 비밀번호 설정 (피그마 P02). 비밀번호 규칙은 회원가입과 같다 */
public record PasswordResetRequest(
	@Schema(description = "인증번호 확인 응답의 resetToken") @NotBlank String resetToken,
	@Schema(description = "영문·숫자·특수문자를 모두 넣어 8~20자", example = "newPass123!")
	@NotBlank @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z\\d]).{8,20}$",
		message = "비밀번호는 영문·숫자·특수문자를 모두 넣어 8~20자로 입력해 주세요.") String newPassword,
	@NotBlank String newPasswordConfirm
) {
}
