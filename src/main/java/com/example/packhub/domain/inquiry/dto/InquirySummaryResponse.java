package com.example.packhub.domain.inquiry.dto;

import com.example.packhub.domain.inquiry.entity.Inquiry;
import com.example.packhub.domain.inquiry.entity.InquiryStatus;
import com.example.packhub.domain.inquiry.entity.InquiryType;
import java.time.LocalDateTime;

/** 문의 목록 한 줄 (내 문의 13-5, 관리자 15-6 공용). 화면의 문의 번호(PH-Q-0003)는 inquiryId로 만든다 */
public record InquirySummaryResponse(
	Long inquiryId,
	InquiryType inquiryType,
	String title,
	InquiryStatus status,
	LocalDateTime createdAt
) {

	public static InquirySummaryResponse from(Inquiry inquiry) {
		return new InquirySummaryResponse(inquiry.getInquiryId(), inquiry.getInquiryType(), inquiry.getTitle(),
			inquiry.getStatus(), inquiry.getCreatedAt());
	}
}
