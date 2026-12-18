package com.example.packhub.domain.inquiry.dto;

import com.example.packhub.domain.inquiry.entity.Inquiry;
import com.example.packhub.domain.inquiry.entity.InquiryStatus;
import com.example.packhub.domain.inquiry.entity.InquiryType;
import java.time.LocalDateTime;

/**
 * 관리자 문의 상세 (15-6 답변 팝업).
 *
 * @param memberName 문의한 회원의 이름. 회원이 없거나 이름이 없으면 null
 * @param attachment 첨부파일. 없으면 null
 * @param answer     답변. 답변 전이면 null
 * @param answeredBy 답변한 관리자. 답변 전이면 null
 */
public record AdminInquiryResponse(
	Long inquiryId,
	Long memberId,
	String memberName,
	InquiryType inquiryType,
	String replyEmail,
	String title,
	String content,
	InquiryStatus status,
	LocalDateTime createdAt,
	InquiryAttachmentResponse attachment,
	InquiryAnswerResponse answer,
	Long answeredBy
) {

	public static AdminInquiryResponse of(Inquiry inquiry, String memberName, InquiryAttachmentResponse attachment) {
		return new AdminInquiryResponse(inquiry.getInquiryId(), inquiry.getMemberId(), memberName,
			inquiry.getInquiryType(), inquiry.getReplyEmail(), inquiry.getTitle(), inquiry.getContent(),
			inquiry.getStatus(), inquiry.getCreatedAt(), attachment, InquiryAnswerResponse.from(inquiry),
			inquiry.getAnsweredBy());
	}
}
