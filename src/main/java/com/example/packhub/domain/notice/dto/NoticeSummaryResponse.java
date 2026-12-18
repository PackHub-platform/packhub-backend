package com.example.packhub.domain.notice.dto;

import com.example.packhub.domain.notice.entity.Notice;
import java.time.LocalDateTime;

/** 사용자 공지 목록 한 줄 (13-2). important면 번호 대신 "중요"를 보여 준다 */
public record NoticeSummaryResponse(Long noticeId, String title, boolean important, LocalDateTime createdAt) {

	public static NoticeSummaryResponse from(Notice notice) {
		return new NoticeSummaryResponse(notice.getNoticeId(), notice.getTitle(), notice.isImportant(),
			notice.getCreatedAt());
	}
}
