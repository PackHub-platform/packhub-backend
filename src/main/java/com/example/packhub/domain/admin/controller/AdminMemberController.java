package com.example.packhub.domain.admin.controller;

import com.example.packhub.domain.admin.dto.AdminAutoRenewRequest;
import com.example.packhub.domain.admin.dto.AdminMemberAccountRequest;
import com.example.packhub.domain.admin.dto.AdminMemberDetailResponse;
import com.example.packhub.domain.admin.dto.AdminMemberPageResponse;
import com.example.packhub.domain.admin.dto.AdminMemberSearchRequest;
import com.example.packhub.domain.admin.dto.AdminMemberSummaryResponse;
import com.example.packhub.domain.admin.service.AdminMemberService;
import com.example.packhub.global.common.ApiResponse;
import com.example.packhub.global.security.CurrentMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "관리자 - 회원")
@RestController
@RequestMapping("/api/v1/admin/members")
@RequiredArgsConstructor
public class AdminMemberController {

	private final AdminMemberService adminMemberService;

	@Operation(summary = "회원 현황 (15-1 상단)",
		description = "관리자만. 일반·기업회원 수(탈퇴·관리자 제외, 정지 포함)와 기업회원의 이용 중 이용권 플랜별 인원"
			+ "(유료·관리자 무료 합계), 이용권이 없는 기업회원 수.")
	@GetMapping("/summary")
	public ApiResponse<AdminMemberSummaryResponse> getSummary() {
		return ApiResponse.ok(adminMemberService.getSummary());
	}

	@Operation(summary = "회원 목록 (15-1)",
		description = "관리자만. 가입 최신 순. filter를 보내지 않으면 탈퇴 회원 제외(삭제 제외). "
			+ "GENERAL·COMPANY도 탈퇴 회원 제외, SUSPENDED·ACTIVE·WITHDRAWN은 그 상태만. keyword는 회원 이름·업체명에서 찾는다. "
			+ "subscription은 이용 중 이용권(없으면 null).")
	@GetMapping
	public ApiResponse<AdminMemberPageResponse> getMembers(
		@ParameterObject @Valid @ModelAttribute AdminMemberSearchRequest request) {
		return ApiResponse.ok(adminMemberService.getMembers(request));
	}

	@Operation(summary = "회원 통합 관리 팝업 (15-2·15-3)",
		description = "관리자만. memo는 가장 최근에 저장한 변경 사유(없으면 null)로, 팝업의 사유 칸에 채운다. "
			+ "기업회원은 subscription(이용 중 이용권, 없으면 null)과 payments(최근 결제 5건, 결제 대기 제외)를 준다. "
			+ "없는 회원·관리자 계정은 404 MEMBER_NOT_FOUND.")
	@GetMapping("/{memberId}")
	public ApiResponse<AdminMemberDetailResponse> getMember(@PathVariable Long memberId) {
		return ApiResponse.ok(adminMemberService.getMember(memberId));
	}

	@Operation(summary = "계정 관리 저장 (15-2·15-3)",
		description = "관리자만. status가 바뀌면 정지(SUSPENDED, 모든 기기 로그아웃)·해제(ACTIVE)하고 사유는 필수(500자 이하, "
			+ "없으면 400 INVALID_INPUT). reason은 상태와 관계없이 회원 메모에 덮어쓰고, 상태가 그대로인데 비워 보내면 메모를 지운다. "
			+ "삭제(WITHDRAWN)는 회원 탈퇴와 같은 처리(이용권 즉시 종료·환불 없음, 업체·글 삭제, 채팅방 나가기, 개인정보 가리기, "
			+ "모든 기기 로그아웃, 메모 삭제)이고 되돌릴 수 없다. 사유 필수, 사유는 상태 변경 이력에 남는다. 결제 결과 확인 중이면 "
			+ "409 PAYMENT_RESULT_PENDING(아무것도 바뀌지 않음). 탈퇴한 회원은 409 INVALID_MEMBER_STATUS_TRANSITION. "
			+ "응답은 팝업 조회와 같다.")
	@PutMapping("/{memberId}/account")
	public ApiResponse<AdminMemberDetailResponse> updateAccount(@CurrentMember Long adminId,
		@PathVariable Long memberId, @Valid @RequestBody AdminMemberAccountRequest request) {
		return ApiResponse.ok(adminMemberService.updateAccount(adminId, memberId, request));
	}

	@Operation(summary = "자동결제 변경 (15-3)",
		description = "관리자만. autoRenew=false(갱신 중단)는 해지 예약(종료일까지 이용, 다음 결제 안 함, 환불 없음), "
			+ "true(정상)는 해지 예약 취소. 이미 그 상태면 바꾸지 않는다. 결제일이 지났는데 정기결제(매일 10시) 전이거나 요금 미납 "
			+ "재시도 중인 이용권은 이용기간이 이미 끝나 있어서, 갱신 중단하면 바로 이용이 끝나고 되돌릴 수 없다(회원 해지와 같음). "
			+ "이용 중 이용권이 없으면(일반회원 포함) "
			+ "404 SUBSCRIPTION_NOT_FOUND, 결제 결과 확인 중이면 409 PAYMENT_RESULT_PENDING. 응답은 팝업 조회와 같다.")
	@PutMapping("/{memberId}/subscription/auto-renew")
	public ApiResponse<AdminMemberDetailResponse> changeAutoRenew(@PathVariable Long memberId,
		@Valid @RequestBody AdminAutoRenewRequest request) {
		return ApiResponse.ok(adminMemberService.changeAutoRenew(memberId, request));
	}
}
