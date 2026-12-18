package com.example.packhub.domain.member.controller;

import com.example.packhub.domain.member.dto.FindIdResponse;
import com.example.packhub.domain.member.dto.PasswordResetRequest;
import com.example.packhub.domain.member.dto.PasswordResetResponse;
import com.example.packhub.domain.member.dto.PasswordResetTokenResponse;
import com.example.packhub.domain.member.service.AccountRecoveryService;
import com.example.packhub.domain.verification.dto.EmailVerificationConfirmRequest;
import com.example.packhub.domain.verification.dto.EmailVerificationRequest;
import com.example.packhub.domain.verification.dto.PhoneVerificationConfirmRequest;
import com.example.packhub.domain.verification.dto.PhoneVerificationRequest;
import com.example.packhub.domain.verification.dto.VerificationSendResponse;
import com.example.packhub.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "아이디 찾기·비밀번호 재설정")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AccountRecoveryController {

	private static final String SEND_RULES = "인증번호 6자리를 보낸다(5분 유효, 60초 뒤 재발송). ";
	private static final String CONFIRM_RULES = "5회 틀리면 다시 받아야 한다. 한 번 인증을 마친 번호는 다시 쓸 수 없다(400 VERIFICATION_ALREADY_USED). ";

	private final AccountRecoveryService accountRecoveryService;

	@Operation(summary = "아이디 찾기 인증번호 발송 (2-2)",
		description = "로그인 없이 부른다. 가입할 때 등록한 휴대폰 번호(하이픈 없이 숫자만)로 보낸다. " + SEND_RULES
			+ "가입하지 않은 번호에도 보내고, 결과는 확인 단계에서 알려 준다. "
			+ "문자 발송이 아직 없어 서버 로그로 출력하고, 로컬·개발 서버에서는 응답 code에도 넣어 준다.")
	@PostMapping("/find-id/phone-verifications")
	public ApiResponse<VerificationSendResponse> sendFindIdCode(@Valid @RequestBody PhoneVerificationRequest request) {
		return ApiResponse.ok(accountRecoveryService.sendFindIdCode(request.phone()));
	}

	@Operation(summary = "아이디 찾기 인증번호 확인 → 결과 (2-2)",
		description = CONFIRM_RULES + "맞으면 이 번호로 가입한 계정의 로그인 이메일을 준다(found=true). "
			+ "가입한 계정이 없으면 found=false이고 나머지는 null이다(피그마 A06).")
	@PostMapping("/find-id/phone-verifications/confirm")
	public ApiResponse<FindIdResponse> findId(@Valid @RequestBody PhoneVerificationConfirmRequest request) {
		return ApiResponse.ok(accountRecoveryService.findId(request.phone(), request.code()));
	}

	@Operation(summary = "비밀번호 재설정 인증번호 발송 (2-2)",
		description = "로그인 없이 부른다. 가입한 이메일로 메일을 보낸다. " + SEND_RULES
			+ "가입하지 않은 이메일이면 404 MEMBER_NOT_FOUND다. 로컬·개발 서버에서는 응답 code에도 넣어 준다.")
	@PostMapping("/password-reset/email-verifications")
	public ApiResponse<VerificationSendResponse> sendResetCode(@Valid @RequestBody EmailVerificationRequest request) {
		return ApiResponse.ok(accountRecoveryService.sendResetCode(request.email()));
	}

	@Operation(summary = "비밀번호 재설정 인증번호 확인 → 재설정 토큰 (2-2)",
		description = CONFIRM_RULES + "맞으면 1회용 resetToken을 준다. 10분 안에(expiresAt) 새 비밀번호와 함께 한 번만 보낼 수 있다. "
			+ "토큰은 화면 상태로만 들고 있고 저장하지 않는다.")
	@PostMapping("/password-reset/email-verifications/confirm")
	public ApiResponse<PasswordResetTokenResponse> issueResetToken(
		@Valid @RequestBody EmailVerificationConfirmRequest request) {
		return ApiResponse.ok(accountRecoveryService.issueResetToken(request.email(), request.code()));
	}

	@Operation(summary = "새 비밀번호 설정 (2-2)",
		description = "resetToken과 새 비밀번호를 보낸다. 비밀번호 규칙은 회원가입과 같다(영문·숫자·특수문자, 8~20자). "
			+ "바꾸면 이 계정으로 로그인된 모든 기기가 로그아웃되고(Refresh Token 폐기), 새 비밀번호로 다시 로그인해야 한다. "
			+ "확인 칸이 다르면 400 PASSWORD_CONFIRM_MISMATCH, 토큰이 없거나 10분이 지났거나 이미 썼으면 400 INVALID_PASSWORD_RESET_TOKEN이다.")
	@PostMapping("/password-reset")
	public ApiResponse<PasswordResetResponse> resetPassword(@Valid @RequestBody PasswordResetRequest request) {
		return ApiResponse.ok(accountRecoveryService.resetPassword(request));
	}
}
