package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.post.entity.Post;

/** 작성 업체. 업체명을 누르면 companyId로 업체 상세에 간다 */
public record PostWriterResponse(Long memberId, Long companyId, String name, String industry) {

	public static PostWriterResponse of(Post post, Company company) {
		return new PostWriterResponse(post.getMemberId(), company.getCompanyId(), company.getName(),
			company.getIndustry());
	}
}
