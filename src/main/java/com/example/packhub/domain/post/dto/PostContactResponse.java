package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.post.entity.Post;

/**
 * 글쓴이 연락처 (의뢰자·외주 담당자 등). "개인정보 공개"를 끈 글은 본인이 아니면 isPublic 말고 모두 null이다.
 * 연락시간(hours)은 글에 붙은 업체의 영업시간(업체 등록 때 넣은 값)이다. 업체가 없는 글(일반회원 중고·구직 등)은 null이다.
 */
public record PostContactResponse(boolean isPublic, String name, String phone, String email, String hours) {

	/**
	 * @param company 글에 붙은 업체. 없으면 null
	 */
	public static PostContactResponse of(Post post, Member writer, Company company, boolean visible) {
		if (!visible) {
			return new PostContactResponse(post.isContactPublic(), null, null, null, null);
		}
		return new PostContactResponse(post.isContactPublic(), writer.getName(), writer.getPhone(), writer.getEmail(),
			company == null ? null : company.getBusinessHours());
	}
}
