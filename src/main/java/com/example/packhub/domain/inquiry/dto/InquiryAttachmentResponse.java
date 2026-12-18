package com.example.packhub.domain.inquiry.dto;

/**
 * 문의 첨부파일.
 *
 * @param url 브라우저에서 바로 여는 조회 주소("보기"). 유효 시간이 짧아 화면을 열 때마다 새로 받는다
 */
public record InquiryAttachmentResponse(Long fileId, String originalName, String url) {
}
