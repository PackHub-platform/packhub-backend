package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostStatus;
import java.time.LocalDateTime;

public record PostUpdateResponse(Long postId, PostStatus status, LocalDateTime updatedAt) {

	public static PostUpdateResponse of(Post post, LocalDateTime updatedAt) {
		return new PostUpdateResponse(post.getPostId(), post.getStatus(), updatedAt);
	}
}
