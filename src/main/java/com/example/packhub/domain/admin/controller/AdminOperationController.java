package com.example.packhub.domain.admin.controller;

import com.example.packhub.domain.admin.dto.OperationPageResponse;
import com.example.packhub.domain.admin.dto.OperationSearchRequest;
import com.example.packhub.domain.admin.service.OperationService;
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

@Tag(name = "관리자 - 운영 관리")
@RestController
@RequestMapping("/api/v1/admin/operations")
@RequiredArgsConstructor
public class AdminOperationController {

	private final OperationService operationService;

	@Operation(summary = "운영 관리 목록 (15-4)",
		description = "관리자만. 신고·문의·공지·게시글을 한 목록으로 등록 최신 순. type(REPORT, INQUIRY, NOTICE, POST)을 보내지 않으면 "
			+ "전체. keyword는 제목에서 찾는다(신고는 대상 스냅샷). 삭제된 문의·공지·게시글은 빼고 숨긴 공지·게시글은 넣는다. "
			+ "처리는 기존 API를 쓴다: 신고 /admin/reports/{id}, 문의 /admin/inquiries/{id}, 공지 /admin/notices/{id}, "
			+ "게시글 /admin/posts/{id}.")
	@GetMapping
	public ApiResponse<OperationPageResponse> getOperations(
		@ParameterObject @Valid @ModelAttribute OperationSearchRequest request) {
		return ApiResponse.ok(operationService.getOperations(request));
	}
}
