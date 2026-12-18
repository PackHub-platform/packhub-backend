package com.example.packhub.domain.inquiry.entity;

import com.example.packhub.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 1:1 문의 (13-4, 13-5). 관리자가 답변한다 (15-6) */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Inquiry extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long inquiryId;

	/** 문의한 회원 */
	@Column(nullable = false)
	private Long memberId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private InquiryType inquiryType;

	/** 답변 알림을 받을 이메일. 메일 발송은 아직 없다 */
	@Column(nullable = false, length = 255)
	private String replyEmail;

	@Column(nullable = false, length = 200)
	private String title;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String content;

	private Long attachmentFileId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private InquiryStatus status;

	@Column(columnDefinition = "TEXT")
	private String answerContent;

	/** 답변한 관리자 */
	private Long answeredBy;

	private LocalDateTime answeredAt;

	/** 개인정보 수집·이용에 동의한 시각 */
	@Column(nullable = false)
	private LocalDateTime privacyAgreedAt;

	private LocalDateTime deletedAt;

	public static Inquiry write(Long memberId, InquiryType inquiryType, String replyEmail, String title,
		String content, Long attachmentFileId, LocalDateTime privacyAgreedAt) {
		Inquiry inquiry = new Inquiry();
		inquiry.memberId = memberId;
		inquiry.inquiryType = inquiryType;
		inquiry.replyEmail = replyEmail;
		inquiry.title = title;
		inquiry.content = content;
		inquiry.attachmentFileId = attachmentFileId;
		inquiry.status = InquiryStatus.WAITING;
		inquiry.privacyAgreedAt = privacyAgreedAt;
		return inquiry;
	}

	/** 답변을 저장한다. 이미 답변했으면 덮어쓰고 답변한 관리자·시각도 바꾼다 */
	public void answer(Long adminId, String answerContent, LocalDateTime now) {
		this.answerContent = answerContent;
		this.answeredBy = adminId;
		this.answeredAt = now;
		this.status = InquiryStatus.ANSWERED;
	}
}
