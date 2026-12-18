package com.example.packhub.domain.notice.dto;

import com.example.packhub.domain.notice.entity.Notice;
import java.time.LocalDateTime;

/**
 * 사용자 공지 상세 (13-2).
 *
 * @param attachment 첨부파일. 없으면 null
 * @param previous   이전 글(바로 전에 등록된 공지). 없으면 null
 * @param next       다음 글(바로 뒤에 등록된 공지). 없으면 null
 */
public record NoticeDetailResponse(
	Long noticeId,
	String title,
	String content,
	boolean important,
	LocalDateTime createdAt,
	NoticeAttachmentResponse attachment,
	NoticeLinkResponse previous,
	NoticeLinkResponse next
) {

	public static NoticeDetailResponse of(Notice notice, NoticeAttachmentResponse attachment,
		NoticeLinkResponse previous, NoticeLinkResponse next) {
		return new NoticeDetailResponse(notice.getNoticeId(), notice.getTitle(), notice.getContent(),
			notice.isImportant(), notice.getCreatedAt(), attachment, previous, next);
	}
}
