package com.example.packhub.domain.inquiry.entity;

/**
 * 문의 유형. 기획 확정 전이라 고객센터 FAQ 분류 버튼과 같게 정했다 (2026-12-18). ERD 주석은 "⚠️ 값 목록 확인 중".
 */
public enum InquiryType {
	/** 계정·인증 */
	ACCOUNT,
	/** 업체·게시글 */
	COMPANY_POST,
	/** 결제·구독 */
	PAYMENT,
	/** 채팅·기타 */
	CHAT_ETC
}
