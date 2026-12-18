package com.example.packhub.domain.notice.dto;

import com.example.packhub.domain.notice.entity.Notice;

/** 상세 화면의 이전 글·다음 글 */
public record NoticeLinkResponse(Long noticeId, String title) {

	public static NoticeLinkResponse from(Notice notice) {
		return new NoticeLinkResponse(notice.getNoticeId(), notice.getTitle());
	}
}
