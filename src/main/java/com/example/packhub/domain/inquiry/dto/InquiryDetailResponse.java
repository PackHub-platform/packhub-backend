package com.example.packhub.domain.inquiry.dto;

import com.example.packhub.domain.inquiry.entity.Inquiry;
import com.example.packhub.domain.inquiry.entity.InquiryStatus;
import com.example.packhub.domain.inquiry.entity.InquiryType;
import java.time.LocalDateTime;

/**
 * 내 문의 상세 (13-5).
 *
 * @param attachment 첨부파일. 없으면 null
 * @param answer     관리자 답변. 답변 전이면 null
 * @param previous   내가 바로 전에 접수한 문의. 없으면 null
 * @param next       내가 바로 뒤에 접수한 문의. 없으면 null
 */
public record InquiryDetailResponse(
	Long inquiryId,
	InquiryType inquiryType,
	String replyEmail,
	String title,
	String content,
	InquiryStatus status,
	LocalDateTime createdAt,
	InquiryAttachmentResponse attachment,
	InquiryAnswerResponse answer,
	InquiryLinkResponse previous,
	InquiryLinkResponse next
) {

	public static InquiryDetailResponse of(Inquiry inquiry, InquiryAttachmentResponse attachment,
		InquiryLinkResponse previous, InquiryLinkResponse next) {
		return new InquiryDetailResponse(inquiry.getInquiryId(), inquiry.getInquiryType(), inquiry.getReplyEmail(),
			inquiry.getTitle(), inquiry.getContent(), inquiry.getStatus(), inquiry.getCreatedAt(), attachment,
			InquiryAnswerResponse.from(inquiry), previous, next);
	}
}
