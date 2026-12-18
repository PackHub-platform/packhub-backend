package com.example.packhub.domain.notice.dto;

import com.example.packhub.domain.notice.entity.NoticeStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 공지 작성·수정 요청 (15-8). 수정도 같은 요청으로 전체를 바꾼다.
 *
 * @param content          본문. TEXT 컬럼(한글 약 21,000자)에 들어가도록 20,000자까지
 * @param important        중요 공지. 보내지 않으면 false
 * @param attachmentFileId 첨부파일 1개. notice-attachment 용도로 올린 파일. 없으면 null
 */
public record NoticeSaveRequest(
	@NotBlank @Size(max = 200) String title,
	@NotBlank @Size(max = 20_000) String content,
	@NotNull NoticeStatus status,
	Boolean important,
	Long attachmentFileId
) {

	public NoticeSaveRequest {
		important = Boolean.TRUE.equals(important);
	}
}
