package com.example.packhub.domain.report.entity;

/** 신고 처리 상태 */
public enum ReportStatus {
	/** 처리 대기 */
	PENDING,
	/** 조치함 (숨김·삭제) */
	RESOLVED,
	/** 문제 없음 (정상) */
	REJECTED
}
