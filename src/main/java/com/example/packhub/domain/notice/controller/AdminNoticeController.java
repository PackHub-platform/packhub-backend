package com.example.packhub.domain.notice.controller;

import com.example.packhub.domain.notice.dto.AdminNoticeResponse;
import com.example.packhub.domain.notice.dto.AdminNoticeSearchRequest;
import com.example.packhub.domain.notice.dto.AdminNoticeSummaryResponse;
import com.example.packhub.domain.notice.dto.NoticeIdResponse;
import com.example.packhub.domain.notice.dto.NoticePageResponse;
import com.example.packhub.domain.notice.dto.NoticeSaveRequest;
import com.example.packhub.domain.notice.service.NoticeService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "관리자 - 공지")
@RestController
@RequestMapping("/api/v1/admin/notices")
@RequiredArgsConstructor
public class AdminNoticeController {

	private final NoticeService noticeService;

	@Operation(summary = "공지 목록 (15-8)",
		description = "관리자만. 숨김 공지도 나오고 최신 순이다. status(PUBLISHED, HIDDEN)로 거를 수 있다.")
	@GetMapping
	public ApiResponse<NoticePageResponse<AdminNoticeSummaryResponse>> getNotices(
		@ParameterObject @Valid @ModelAttribute AdminNoticeSearchRequest request) {
		return ApiResponse.ok(noticeService.getNoticesForAdmin(request));
	}

	@Operation(summary = "공지 상세 (15-8 수정 팝업)", description = "관리자만. 숨김 공지도 볼 수 있다.")
	@GetMapping("/{noticeId}")
	public ApiResponse<AdminNoticeResponse> getNotice(@PathVariable Long noticeId) {
		return ApiResponse.ok(noticeService.getNoticeForAdmin(noticeId));
	}

	@Operation(summary = "공지 작성 (15-8)",
		description = "관리자만. status는 PUBLISHED(게시) 또는 HIDDEN(숨김), important는 중요 공지(기본 false). "
			+ "첨부파일은 파일 업로드 API에 NOTICE_ATTACHMENT 용도(PDF·JPG·PNG, 10MB)로 먼저 올린 뒤 fileId를 보낸다.")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<NoticeIdResponse> create(@CurrentMember Long adminId,
		@Valid @RequestBody NoticeSaveRequest request) {
		return ApiResponse.ok(noticeService.create(adminId, request));
	}

	@Operation(summary = "공지 수정 (15-8)",
		description = "관리자만. 작성과 같은 요청으로 전체를 바꾼다. 첨부파일을 빼려면 attachmentFileId를 null로 보낸다. "
			+ "공지를 내리려면 status를 HIDDEN으로 보낸다 (삭제 API는 없다).")
	@PutMapping("/{noticeId}")
	public ApiResponse<AdminNoticeResponse> update(@CurrentMember Long adminId, @PathVariable Long noticeId,
		@Valid @RequestBody NoticeSaveRequest request) {
		return ApiResponse.ok(noticeService.update(adminId, noticeId, request));
	}
}
