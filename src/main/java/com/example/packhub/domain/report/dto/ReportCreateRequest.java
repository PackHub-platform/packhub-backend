package com.example.packhub.domain.report.dto;

import com.example.packhub.domain.report.entity.ReportReason;
import com.example.packhub.domain.report.entity.ReportTargetType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 신고 접수 요청 (14-1).
 *
 * @param targetType     신고 대상 종류 (COMPANY, POST, CHAT_ROOM)
 * @param targetId       업체 ID, 게시글 ID 또는 채팅방 ID
 * @param reason         신고 사유 (임시 목록, 대표님 확인 전)
 * @param content        상세 내용, 5,000자까지
 * @param evidenceFileId 증빙자료 1개. REPORT_EVIDENCE 용도로 올린 본인 파일. 없으면 null
 */
public record ReportCreateRequest(
	@NotNull ReportTargetType targetType,
	@NotNull Long targetId,
	@NotNull ReportReason reason,
	@NotBlank @Size(max = 5_000) String content,
	Long evidenceFileId
) {
}
