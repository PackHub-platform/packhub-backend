package com.example.packhub.domain.inquiry.dto;

import com.example.packhub.domain.inquiry.entity.Inquiry;
import java.time.LocalDateTime;

/** 관리자 답변 */
public record InquiryAnswerResponse(String content, LocalDateTime answeredAt) {

	/** 답변 전이면 null */
	public static InquiryAnswerResponse from(Inquiry inquiry) {
		if (inquiry.getAnswerContent() == null) {
			return null;
		}
		return new InquiryAnswerResponse(inquiry.getAnswerContent(), inquiry.getAnsweredAt());
	}
}
