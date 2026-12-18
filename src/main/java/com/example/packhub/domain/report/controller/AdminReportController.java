package com.example.packhub.domain.report.controller;

import com.example.packhub.domain.report.dto.AdminReportResponse;
import com.example.packhub.domain.report.dto.AdminReportSearchRequest;
import com.example.packhub.domain.report.dto.ReportHandleRequest;
import com.example.packhub.domain.report.dto.ReportPageResponse;
import com.example.packhub.domain.report.service.ReportService;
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

@Tag(name = "관리자 - 신고")
@RestController
@RequestMapping("/api/v1/admin/reports")
@RequiredArgsConstructor
public class AdminReportController {

	private final ReportService reportService;

	@Operation(summary = "신고 목록 (15-5)",
		description = "관리자만. 최신 순. status(PENDING, RESOLVED, REJECTED)와 targetType(COMPANY, POST, CHAT_ROOM)으로 거른다.")
	@GetMapping
	public ApiResponse<ReportPageResponse> getReports(
		@ParameterObject @Valid @ModelAttribute AdminReportSearchRequest request) {
		return ApiResponse.ok(reportService.getReports(request));
	}

	@Operation(summary = "신고 상세 (15-5 신고 처리 팝업)",
		description = "관리자만. target은 대상의 지금 상태(노출·숨김·삭제, 작성자·업체 주인)이고, "
			+ "targetSnapshot은 신고 당시 정보다. 원문 보기는 targetType과 targetId로 화면 주소를 만든다.")
	@GetMapping("/{reportId}")
	public ApiResponse<AdminReportResponse> getReport(@PathVariable Long reportId) {
		return ApiResponse.ok(reportService.getReport(reportId));
	}

	@Operation(summary = "신고 처리 (15-5)",
		description = "관리자만. action은 NONE(정상 → REJECTED), HIDE(숨김 → RESOLVED), DELETE(삭제 → RESOLVED). "
			+ "대상이 이미 숨김·삭제 상태면 조치는 건너뛰고 신고만 처리한다. 채팅방 신고는 NONE만 받고 숨김·삭제는 400 INVALID_REPORT_ACTION(필요하면 회원 관리에서 정지). 한 번만 처리할 수 있고 다시 보내면 409 REPORT_ALREADY_HANDLED. "
			+ "숨김 해제는 게시글 관리(15-7)에서 한다.")
	@PutMapping("/{reportId}/handle")
	public ApiResponse<AdminReportResponse> handle(@CurrentMember Long adminId, @PathVariable Long reportId,
		@Valid @RequestBody ReportHandleRequest request) {
		return ApiResponse.ok(reportService.handle(adminId, reportId, request));
	}
}
