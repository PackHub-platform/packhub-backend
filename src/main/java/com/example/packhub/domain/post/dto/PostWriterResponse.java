package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.post.entity.Post;

/**
 * 작성자. 업체명을 누르면 companyId로 업체 상세에 간다.
 * 일반회원도 쓸 수 있는 게시판(중고장터 등)에서 업체가 없는 글은 companyId·name·industry가 null이다.
 */
public record PostWriterResponse(Long memberId, Long companyId, String name, String industry) {

	public static PostWriterResponse of(Post post, Company company) {
		return new PostWriterResponse(post.getMemberId(), company.getCompanyId(), company.getName(),
			company.getIndustry());
	}

	/** 업체가 없는 작성자 (일반회원 등) */
	public static PostWriterResponse withoutCompany(Post post) {
		return new PostWriterResponse(post.getMemberId(), null, null, null);
	}
}
