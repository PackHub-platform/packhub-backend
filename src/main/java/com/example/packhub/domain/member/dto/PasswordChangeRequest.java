package com.example.packhub.domain.member.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 비밀번호 변경 (10-5). 새 비밀번호 규칙은 회원가입과 같다 */
public record PasswordChangeRequest(
	@Schema(description = "지금 비밀번호", example = "oldPass123!") @NotBlank String currentPassword,
	@Schema(description = "영문·숫자·특수문자를 모두 넣어 8~20자", example = "newPass456@")
	@NotBlank @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z\\d]).{8,20}$",
		message = "비밀번호는 영문·숫자·특수문자를 모두 넣어 8~20자로 입력해 주세요.") String newPassword,
	@NotBlank String newPasswordConfirm
) {
}
