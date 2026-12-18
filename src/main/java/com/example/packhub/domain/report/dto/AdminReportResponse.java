package com.example.packhub.domain.report.dto;

import com.example.packhub.domain.report.entity.Report;
import com.example.packhub.domain.report.entity.ReportAction;
import com.example.packhub.domain.report.entity.ReportReason;
import com.example.packhub.domain.report.entity.ReportStatus;
import com.example.packhub.domain.report.entity.ReportTargetType;
import java.time.LocalDateTime;

/**
 * 관리자 신고 상세 (15-5 신고 처리 팝업).
 *
 * @param reporterName 신고한 회원의 이름. 없으면 null
 * @param target       대상의 지금 상태
 * @param evidence     증빙자료. 없으면 null
 * @param action       처리 조치. 처리 전이면 null
 */
public record AdminReportResponse(
	Long reportId,
	Long reporterId,
	String reporterName,
	ReportTargetType targetType,
	Long targetId,
	String targetSnapshot,
	ReportTargetResponse target,
	ReportReason reason,
	String content,
	ReportEvidenceResponse evidence,
	ReportStatus status,
	ReportAction action,
	String adminMemo,
	Long handledBy,
	LocalDateTime handledAt,
	LocalDateTime createdAt
) {

	public static AdminReportResponse of(Report report, String reporterName, ReportTargetResponse target,
		ReportEvidenceResponse evidence) {
		return new AdminReportResponse(report.getReportId(), report.getReporterId(), reporterName,
			report.getTargetType(), report.getTargetId(), report.getTargetSnapshot(), target, report.getReason(),
			report.getContent(), evidence, report.getStatus(), report.getAction(), report.getAdminMemo(),
			report.getHandledBy(), report.getHandledAt(), report.getCreatedAt());
	}
}
