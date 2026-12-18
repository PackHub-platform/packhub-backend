package com.example.packhub.domain.report.dto;

import com.example.packhub.domain.report.entity.Report;
import com.example.packhub.domain.report.entity.ReportReason;
import com.example.packhub.domain.report.entity.ReportStatus;
import com.example.packhub.domain.report.entity.ReportTargetType;
import java.time.LocalDateTime;

/** 관리자 신고 목록 한 줄 (15-5). 화면의 신고 번호(R-0201)는 reportId로 만든다 */
public record ReportSummaryResponse(
	Long reportId,
	ReportTargetType targetType,
	Long targetId,
	String targetSnapshot,
	ReportReason reason,
	ReportStatus status,
	LocalDateTime createdAt
) {

	public static ReportSummaryResponse from(Report report) {
		return new ReportSummaryResponse(report.getReportId(), report.getTargetType(), report.getTargetId(),
			report.getTargetSnapshot(), report.getReason(), report.getStatus(), report.getCreatedAt());
	}
}
