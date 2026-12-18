package com.example.packhub.domain.member.controller;

import com.example.packhub.domain.member.dto.MyInfoResponse;
import com.example.packhub.domain.member.dto.PasswordChangeRequest;
import com.example.packhub.domain.member.dto.WithdrawalRequest;
import com.example.packhub.domain.member.service.MemberService;
import com.example.packhub.domain.member.service.PasswordService;
import com.example.packhub.domain.member.service.WithdrawalService;
import com.example.packhub.global.common.ApiResponse;
import com.example.packhub.global.security.CurrentMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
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
	private final WithdrawalService withdrawalService;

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

	@Operation(summary = "회원 탈퇴 (10-6)",
		description = "되돌릴 수 없어서 현재 비밀번호로 한 번 더 확인한다. 탈퇴하면 이용 중인 이용권은 바로 끝나고(남은 기간 환불 없음, 자동결제 중지), "
			+ "업체와 내가 쓴 글은 모두 삭제되고, 모든 기기에서 로그아웃된다. 채팅방은 상대를 위해 남고 상대에게는 \"탈퇴한 회원\"으로 보인다. "
			+ "같은 이메일·휴대폰으로 바로 다시 가입할 수 있다(새 계정). "
			+ "비밀번호가 틀리면 400 CURRENT_PASSWORD_MISMATCH, 결제 결과를 확인하는 중이면 409 PAYMENT_RESULT_PENDING(잠시 뒤 다시 시도), "
			+ "이미 탈퇴했으면 403 MEMBER_WITHDRAWN이다. 탈퇴 확인 창에 \"남은 이용 기간은 환불되지 않습니다\"를 안내해 주세요.")
	@PostMapping("/me/withdraw")
	public ApiResponse<Void> withdraw(@CurrentMember Long memberId, @Valid @RequestBody WithdrawalRequest request) {
		withdrawalService.withdraw(memberId, request);
		return ApiResponse.ok();
	}
}
