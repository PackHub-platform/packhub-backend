package com.example.packhub.domain.report.controller;

import com.example.packhub.domain.report.dto.ReportCreateRequest;
import com.example.packhub.domain.report.dto.ReportIdResponse;
import com.example.packhub.domain.report.service.ReportService;
import com.example.packhub.global.common.ApiResponse;
import com.example.packhub.global.security.CurrentMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "신고")
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {

	private final ReportService reportService;

	@Operation(summary = "신고하기 (14-1)",
		description = "로그인한 회원 누구나. targetType은 COMPANY(업체), POST(게시글), CHAT_ROOM(채팅방, 내가 참여한 방만). "
			+ "reason은 FALSE_INFO(허위 정보), SPAM_AD(스팸·광고), ABUSE(욕설·비방), FRAUD(사기·거래 문제), "
			+ "ILLEGAL(불법·유해 정보), OTHER(기타) — 임시 목록이다. "
			+ "증빙자료는 파일 업로드 API에 REPORT_EVIDENCE 용도(PDF·JPG·PNG, 10MB)로 먼저 올린 뒤 fileId를 보낸다. "
			+ "대상이 없거나 숨김·삭제됐으면 404(POST_NOT_FOUND, COMPANY_NOT_FOUND, CHAT_ROOM_NOT_FOUND), 본인 글·업체면 400 CANNOT_REPORT_OWN, "
			+ "같은 대상을 신고하고 처리 대기 중이면 409 REPORT_ALREADY_SUBMITTED.")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ReportIdResponse> submit(@CurrentMember Long memberId,
		@Valid @RequestBody ReportCreateRequest request) {
		return ApiResponse.ok(reportService.submit(memberId, request));
	}
}
