package com.example.packhub.domain.inquiry.controller;

import com.example.packhub.domain.inquiry.dto.AdminInquiryResponse;
import com.example.packhub.domain.inquiry.dto.AdminInquirySearchRequest;
import com.example.packhub.domain.inquiry.dto.InquiryAnswerRequest;
import com.example.packhub.domain.inquiry.dto.InquiryPageResponse;
import com.example.packhub.domain.inquiry.service.InquiryService;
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

@Tag(name = "관리자 - 문의")
@RestController
@RequestMapping("/api/v1/admin/inquiries")
@RequiredArgsConstructor
public class AdminInquiryController {

	private final InquiryService inquiryService;

	@Operation(summary = "문의 목록 (15-6)",
		description = "관리자만. 최신 순. status(WAITING, ANSWERED)로 거르고, keyword는 제목·내용에서 찾는다.")
	@GetMapping
	public ApiResponse<InquiryPageResponse> getInquiries(
		@ParameterObject @Valid @ModelAttribute AdminInquirySearchRequest request) {
		return ApiResponse.ok(inquiryService.getInquiriesForAdmin(request));
	}

	@Operation(summary = "문의 상세 (15-6 답변 팝업)", description = "관리자만. 문의자 이름(memberName)과 기존 답변을 포함한다.")
	@GetMapping("/{inquiryId}")
	public ApiResponse<AdminInquiryResponse> getInquiry(@PathVariable Long inquiryId) {
		return ApiResponse.ok(inquiryService.getInquiryForAdmin(inquiryId));
	}

	@Operation(summary = "문의 답변 저장 (15-6)",
		description = "관리자만. 상태가 ANSWERED가 된다. 이미 답변했으면 덮어쓰고 답변 시각도 바뀐다. 답변 메일은 아직 보내지 않는다.")
	@PutMapping("/{inquiryId}/answer")
	public ApiResponse<AdminInquiryResponse> answer(@CurrentMember Long adminId, @PathVariable Long inquiryId,
		@Valid @RequestBody InquiryAnswerRequest request) {
		return ApiResponse.ok(inquiryService.answer(adminId, inquiryId, request));
	}
}
