package com.example.packhub.domain.notice.dto;

/**
 * 공지 첨부파일.
 *
 * @param downloadUrl 원래 파일 이름으로 내려받는 주소. 유효 시간이 짧아 화면을 열 때마다 새로 받는다
 */
public record NoticeAttachmentResponse(Long fileId, String originalName, String downloadUrl) {
}
