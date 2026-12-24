package com.example.packhub.domain.report.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 신고 사유. ERD 주석은 "⚠️ 값 목록 확인 중"이고 대표님께 확인하기 전까지 쓰는 임시 목록이다 (2026-12-18).
 * DB에는 상수 이름을 저장한다. 표시명은 관리자 운영 관리 목록(15-4)의 제목("허위 정보 신고")에 쓴다.
 */
@Getter
@RequiredArgsConstructor
public enum ReportReason {
	FALSE_INFO("허위 정보"),
	SPAM_AD("스팸·광고"),
	ABUSE("욕설·비방"),
	FRAUD("사기·거래 문제"),
	ILLEGAL("불법·유해 정보"),
	OTHER("기타");

	private final String label;
}
