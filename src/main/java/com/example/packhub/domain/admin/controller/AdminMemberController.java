package com.example.packhub.domain.admin.controller;

import com.example.packhub.domain.admin.dto.AdminMemberPageResponse;
import com.example.packhub.domain.admin.dto.AdminMemberSearchRequest;
import com.example.packhub.domain.admin.dto.AdminMemberSummaryResponse;
import com.example.packhub.domain.admin.service.AdminMemberService;
import com.example.packhub.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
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
}
