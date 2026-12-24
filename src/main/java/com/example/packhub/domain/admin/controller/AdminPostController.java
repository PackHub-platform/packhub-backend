package com.example.packhub.domain.admin.controller;

import com.example.packhub.domain.admin.dto.AdminPostResponse;
import com.example.packhub.domain.admin.dto.AdminPostVisibilityRequest;
import com.example.packhub.domain.admin.service.AdminPostService;
import com.example.packhub.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "관리자 - 게시글")
@RestController
@RequestMapping("/api/v1/admin/posts")
@RequiredArgsConstructor
public class AdminPostController {

	private final AdminPostService adminPostService;

	@Operation(summary = "게시글 숨김·숨김 해제 (15-7)",
		description = "관리자만. HIDDEN이면 목록·상세에서 안 보이고, VISIBLE이면 다시 보인다. 이미 그 상태면 바꾸지 않고 200. "
			+ "없거나 삭제된 글은 404 POST_NOT_FOUND.")
	@PutMapping("/{postId}/visibility")
	public ApiResponse<AdminPostResponse> changeVisibility(@PathVariable Long postId,
		@Valid @RequestBody AdminPostVisibilityRequest request) {
		return ApiResponse.ok(adminPostService.changeVisibility(postId, request.visibility()));
	}

	@Operation(summary = "게시글 삭제 (15-7)",
		description = "관리자만. 삭제 표시만 하고 되돌릴 수 없다. 없거나 이미 삭제된 글은 404 POST_NOT_FOUND.")
	@DeleteMapping("/{postId}")
	public ApiResponse<Void> delete(@PathVariable Long postId) {
		adminPostService.delete(postId);
		return ApiResponse.ok();
	}
}
