package com.example.packhub.domain.admin.dto;

/**
 * 관리자 회원 목록 필터 (15-1, 피그마 드롭다운). 보내지 않으면 "삭제 제외"(탈퇴하지 않은 회원 전체)다.
 * 일반·기업은 탈퇴한 회원을 빼고, 정지·정상·삭제는 그 상태만 보여 준다.
 */
public enum AdminMemberFilter {
	/** 일반회원 (탈퇴 제외) */
	GENERAL,
	/** 기업회원 (탈퇴 제외) */
	COMPANY,
	/** 정지 */
	SUSPENDED,
	/** 정상 */
	ACTIVE,
	/** 삭제 (회원 탈퇴) */
	WITHDRAWN
}
