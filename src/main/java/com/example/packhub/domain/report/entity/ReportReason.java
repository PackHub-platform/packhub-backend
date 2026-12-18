package com.example.packhub.domain.report.entity;

/**
 * 신고 사유. ERD 주석은 "⚠️ 값 목록 확인 중"이고 대표님께 확인하기 전까지 쓰는 임시 목록이다 (2026-12-18).
 */
public enum ReportReason {
	/** 허위 정보 */
	FALSE_INFO,
	/** 스팸·광고 */
	SPAM_AD,
	/** 욕설·비방 */
	ABUSE,
	/** 사기·거래 문제 */
	FRAUD,
	/** 불법·유해 정보 */
	ILLEGAL,
	/** 기타 */
	OTHER
}
