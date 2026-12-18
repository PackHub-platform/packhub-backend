package com.example.packhub.domain.report.entity;

/**
 * 신고 대상 종류. ERD에는 MEMBER도 있지만 회원 신고는 화면에서 들어오는 곳이 없어 받지 않는다.
 */
public enum ReportTargetType {
	COMPANY,
	POST,
	/** 채팅방. 신고당하는 회원은 신고자가 아닌 쪽 참여자다 */
	CHAT_ROOM
}
