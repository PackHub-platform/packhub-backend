package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.post.entity.Post;

/**
 * 글쓴이 연락처 (의뢰자·외주 담당자 등). "개인정보 공개"를 끈 글은 본인이 아니면 isPublic 말고 모두 null이다.
 * 연락시간(hours)은 입력할 곳이 정해지지 않아 지금은 항상 null이다.
 */
public record PostContactResponse(boolean isPublic, String name, String phone, String email, String hours) {

	public static PostContactResponse of(Post post, Member writer, boolean visible) {
		if (!visible) {
			return new PostContactResponse(post.isContactPublic(), null, null, null, null);
		}
		return new PostContactResponse(post.isContactPublic(), writer.getName(), writer.getPhone(), writer.getEmail(),
			null);
	}
}
