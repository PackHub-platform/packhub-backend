package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostStatus;
import java.time.LocalDateTime;

public record PostCreateResponse(Long postId, PostStatus status, LocalDateTime createdAt) {

	public static PostCreateResponse from(Post post) {
		return new PostCreateResponse(post.getPostId(), post.getStatus(), post.getCreatedAt());
	}
}
