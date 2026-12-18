package com.example.packhub.domain.notice.controller;

import com.example.packhub.domain.notice.dto.NoticeDetailResponse;
import com.example.packhub.domain.notice.dto.NoticePageResponse;
import com.example.packhub.domain.notice.dto.NoticeSearchRequest;
import com.example.packhub.domain.notice.dto.NoticeSummaryResponse;
import com.example.packhub.domain.notice.service.NoticeService;
import com.example.packhub.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "공지사항")
@RestController
@RequestMapping("/api/v1/notices")
@RequiredArgsConstructor
public class NoticeController {

	private final NoticeService noticeService;

	@Operation(summary = "공지 목록 (13-2)",
		description = "로그인 없이 볼 수 있다. 게시된 공지만, 중요 공지(important) 먼저, 그다음 최신 순이다. "
			+ "keyword는 제목이나 내용에 포함되면 찾는다. page는 1부터 시작하고 기본 10개다.")
	@GetMapping
	public ApiResponse<NoticePageResponse<NoticeSummaryResponse>> getNotices(
		@ParameterObject @Valid @ModelAttribute NoticeSearchRequest request) {
		return ApiResponse.ok(noticeService.getNotices(request));
	}

	@Operation(summary = "공지 상세 (13-2)",
		description = "로그인 없이 볼 수 있다. previous는 바로 전에 등록된 공지, next는 바로 뒤에 등록된 공지이고 없으면 null이다. "
			+ "첨부파일의 downloadUrl은 원래 파일 이름으로 내려받는 주소이고 유효 시간이 짧다. "
			+ "숨김·삭제됐거나 없는 공지는 404 NOTICE_NOT_FOUND다.")
	@GetMapping("/{noticeId}")
	public ApiResponse<NoticeDetailResponse> getNotice(@PathVariable Long noticeId) {
		return ApiResponse.ok(noticeService.getNotice(noticeId));
	}
}
