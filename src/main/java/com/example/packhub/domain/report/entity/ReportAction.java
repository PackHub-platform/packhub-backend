package com.example.packhub.domain.report.entity;

/**
 * 관리자 처리 조치. 피그마 신고 처리 팝업의 정상·숨김·삭제다.
 * ERD에 있는 SUSPEND_MEMBER(회원 정지)는 화면에 없어 쓰지 않고, 정지는 회원 관리(15-2)에서 한다.
 * 채팅방은 숨기거나 지울 방법이 없어 정상(NONE)만 받는다.
 */
public enum ReportAction {
	/** 정상: 대상에 아무것도 하지 않는다 → REJECTED */
	NONE,
	/** 숨김 → RESOLVED */
	HIDE,
	/** 삭제 → RESOLVED */
	DELETE
}
