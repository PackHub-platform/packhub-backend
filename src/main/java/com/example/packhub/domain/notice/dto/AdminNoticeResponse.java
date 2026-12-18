package com.example.packhub.domain.notice.dto;

import com.example.packhub.domain.notice.entity.Notice;
import com.example.packhub.domain.notice.entity.NoticeStatus;
import java.time.LocalDateTime;

/**
 * 관리자 공지 상세 (15-8 수정 팝업).
 *
 * @param attachment 첨부파일. 없으면 null
 */
public record AdminNoticeResponse(
	Long noticeId,
	Long authorId,
	String title,
	String content,
	NoticeStatus status,
	boolean important,
	NoticeAttachmentResponse attachment,
	LocalDateTime createdAt,
	LocalDateTime updatedAt
) {

	public static AdminNoticeResponse of(Notice notice, NoticeAttachmentResponse attachment) {
		return new AdminNoticeResponse(notice.getNoticeId(), notice.getAuthorId(), notice.getTitle(),
			notice.getContent(), notice.getStatus(), notice.isImportant(), attachment, notice.getCreatedAt(),
			notice.getUpdatedAt());
	}
}
