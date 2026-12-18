package com.example.packhub.domain.notice.dto;

import com.example.packhub.domain.notice.entity.Notice;
import com.example.packhub.domain.notice.entity.NoticeStatus;
import java.time.LocalDateTime;

/** 관리자 공지 목록 한 줄 (15-8) */
public record AdminNoticeSummaryResponse(
	Long noticeId,
	String title,
	NoticeStatus status,
	boolean important,
	LocalDateTime createdAt
) {

	public static AdminNoticeSummaryResponse from(Notice notice) {
		return new AdminNoticeSummaryResponse(notice.getNoticeId(), notice.getTitle(), notice.getStatus(),
			notice.isImportant(), notice.getCreatedAt());
	}
}
