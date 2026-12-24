package com.example.packhub.domain.admin.dto;

import com.example.packhub.domain.post.dto.PostReference;
import com.example.packhub.domain.post.entity.PostType;
import com.example.packhub.domain.post.entity.PostVisibility;

/** 관리자 게시글 관리(15-7) 결과: 바뀐 뒤의 노출 상태 */
public record AdminPostResponse(Long postId, PostType postType, String title, PostVisibility visibility) {

	public static AdminPostResponse from(PostReference post) {
		return new AdminPostResponse(post.postId(), post.postType(), post.title(), post.visibility());
	}
}
