package com.example.packhub.domain.admin.dto;

/** 관리자 운영 관리 목록(15-4)의 유형. 프론트는 앞글자로 번호를 만든다 (R-0201, Q-0102, N-0012, P-1034) */
public enum OperationType {
	/** 신고 (15-5) */
	REPORT,
	/** 1:1 문의 (15-6) */
	INQUIRY,
	/** 공지 (15-8) */
	NOTICE,
	/** 게시글 관리 (15-7) */
	POST
}
