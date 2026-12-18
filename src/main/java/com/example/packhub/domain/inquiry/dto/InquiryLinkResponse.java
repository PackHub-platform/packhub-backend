package com.example.packhub.domain.inquiry.dto;

import com.example.packhub.domain.inquiry.entity.Inquiry;

/** 상세 화면의 이전 글·다음 글 */
public record InquiryLinkResponse(Long inquiryId, String title) {

	public static InquiryLinkResponse from(Inquiry inquiry) {
		return new InquiryLinkResponse(inquiry.getInquiryId(), inquiry.getTitle());
	}
}
