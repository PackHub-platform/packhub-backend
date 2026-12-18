package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostStatus;
import com.example.packhub.domain.post.entity.PostType;
import com.example.packhub.domain.post.entity.PostVisibility;

/**
 * 다른 도메인(신고·관리자)이 게시글을 가리킬 때 쓰는 최소 정보. 엔티티를 넘기지 않으려고 따로 둔다.
 *
 * @param memberId 작성자. 신고당한 회원으로 쓴다
 */
public record PostReference(
	Long postId,
	Long memberId,
	PostType postType,
	String title,
	PostStatus status,
	PostVisibility visibility
) {

	public static PostReference from(Post post) {
		return new PostReference(post.getPostId(), post.getMemberId(), post.getPostType(), post.getTitle(),
			post.getStatus(), post.getVisibility());
	}
}
