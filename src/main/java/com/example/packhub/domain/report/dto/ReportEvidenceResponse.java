package com.example.packhub.domain.report.dto;

/**
 * 증빙자료.
 *
 * @param url 브라우저에서 바로 여는 조회 주소("열기"). 유효 시간이 짧다
 */
public record ReportEvidenceResponse(Long fileId, String originalName, String url) {
}
