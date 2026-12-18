package com.example.packhub.domain.member.controller;

import com.example.packhub.domain.member.dto.MyInfoResponse;
import com.example.packhub.domain.member.dto.PasswordChangeRequest;
import com.example.packhub.domain.member.service.MemberService;
import com.example.packhub.domain.member.service.PasswordService;
import com.example.packhub.global.common.ApiResponse;
import com.example.packhub.global.security.CurrentMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "회원")
@RestController
@RequestMapping("/api/v1/members")
@RequiredArgsConstructor
public class MemberController {

	private final MemberService memberService;
	private final PasswordService passwordService;

	@Operation(summary = "내 정보·권한 조회 (16-1)",
		description = "앱을 처음 열 때와 로그인 직후에 호출한다. memberType(기업회원인지), businessVerificationStatus(APPROVED인지), "
			+ "companyId(업체 등록했는지), hasActiveSubscription(이용권 이용 중인지)으로 화면 접근을 미리 판단한다. "
			+ "서버도 API마다 같은 조건을 다시 검사한다.")
	@GetMapping("/me")
	public ApiResponse<MyInfoResponse> getMe(@CurrentMember Long memberId) {
		return ApiResponse.ok(memberService.getMe(memberId));
	}

	@Operation(summary = "비밀번호 변경 (10-5)",
		description = "계정 관리 화면에서 부른다. 현재 비밀번호를 확인한 뒤 바꾼다. 새 비밀번호 규칙은 회원가입과 같다(영문·숫자·특수문자, 8~20자). "
			+ "바꾸면 지금 기기를 포함해 이 계정으로 로그인된 모든 기기가 로그아웃되고(Refresh Token 폐기), 새 비밀번호로 다시 로그인해야 한다. "
			+ "확인 칸이 다르면 400 PASSWORD_CONFIRM_MISMATCH, 현재 비밀번호가 틀리면 400 CURRENT_PASSWORD_MISMATCH, "
			+ "현재와 같으면 400 SAME_AS_CURRENT_PASSWORD다. 회원 정보(이름·휴대폰·이메일·회원 유형)는 GET /api/v1/members/me로 보여 준다.")
	@PutMapping("/me/password")
	public ApiResponse<Void> changePassword(@CurrentMember Long memberId,
		@Valid @RequestBody PasswordChangeRequest request) {
		passwordService.changePassword(memberId, request);
		return ApiResponse.ok();
	}
}
