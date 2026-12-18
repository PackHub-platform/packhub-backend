package com.example.packhub.domain.inquiry.dto;

import com.example.packhub.domain.inquiry.entity.InquiryType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 문의 작성 요청 (13-4).
 *
 * @param replyEmail       답변 알림 이메일. 지금은 저장만 하고 메일은 보내지 않는다
 * @param content          문의 내용. TEXT 컬럼(한글 약 21,000자)에 들어가도록 20,000자까지
 * @param attachmentFileId 첨부파일 1개. INQUIRY_ATTACHMENT 용도로 올린 본인 파일. 없으면 null
 * @param privacyAgreed    개인정보 수집·이용 확인. true가 아니면 400 PRIVACY_AGREEMENT_REQUIRED
 */
public record InquiryCreateRequest(
	@NotNull InquiryType inquiryType,
	@NotBlank @Email @Size(max = 255) String replyEmail,
	@NotBlank @Size(max = 200) String title,
	@NotBlank @Size(max = 20_000) String content,
	Long attachmentFileId,
	Boolean privacyAgreed
) {
}
