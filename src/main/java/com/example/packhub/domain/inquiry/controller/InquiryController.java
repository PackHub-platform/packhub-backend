package com.example.packhub.domain.inquiry.controller;

import com.example.packhub.domain.inquiry.dto.InquiryCreateRequest;
import com.example.packhub.domain.inquiry.dto.InquiryDetailResponse;
import com.example.packhub.domain.inquiry.dto.InquiryIdResponse;
import com.example.packhub.domain.inquiry.dto.InquiryPageResponse;
import com.example.packhub.domain.inquiry.dto.MyInquirySearchRequest;
import com.example.packhub.domain.inquiry.service.InquiryService;
import com.example.packhub.global.common.ApiResponse;
import com.example.packhub.global.security.CurrentMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "1:1 문의")
@RestController
@RequestMapping("/api/v1/inquiries")
@RequiredArgsConstructor
public class InquiryController {

	private final InquiryService inquiryService;

	@Operation(summary = "문의 작성 (13-4)",
		description = "로그인한 회원 누구나. inquiryType은 ACCOUNT(계정·인증), COMPANY_POST(업체·게시글), "
			+ "PAYMENT(결제·구독), CHAT_ETC(채팅·기타). privacyAgreed가 true가 아니면 400 PRIVACY_AGREEMENT_REQUIRED. "
			+ "첨부파일은 파일 업로드 API에 INQUIRY_ATTACHMENT 용도(PDF·JPG·PNG, 10MB)로 먼저 올린 뒤 fileId를 보낸다. "
			+ "답변 알림 이메일은 저장만 하고 아직 메일을 보내지 않는다.")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<InquiryIdResponse> create(@CurrentMember Long memberId,
		@Valid @RequestBody InquiryCreateRequest request) {
		return ApiResponse.ok(inquiryService.create(memberId, request));
	}

	@Operation(summary = "내 문의 내역 (13-5)",
		description = "최신 순. status(WAITING 답변 대기, ANSWERED 답변 완료)로 거를 수 있다. page는 1부터, 기본 10개.")
	@GetMapping("/me")
	public ApiResponse<InquiryPageResponse> getMine(@CurrentMember Long memberId,
		@ParameterObject @Valid @ModelAttribute MyInquirySearchRequest request) {
		return ApiResponse.ok(inquiryService.getMine(memberId, request));
	}

	@Operation(summary = "내 문의 상세 (13-5)",
		description = "내 문의만 볼 수 있고, 남의 문의이거나 없으면 404 INQUIRY_NOT_FOUND. answer는 답변 전이면 null. "
			+ "previous·next는 내가 바로 전·뒤에 접수한 문의이고 없으면 null.")
	@GetMapping("/{inquiryId}")
	public ApiResponse<InquiryDetailResponse> getMyInquiry(@CurrentMember Long memberId,
		@PathVariable Long inquiryId) {
		return ApiResponse.ok(inquiryService.getMyInquiry(memberId, inquiryId));
	}
}
