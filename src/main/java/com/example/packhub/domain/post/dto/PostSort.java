package com.example.packhub.domain.post.dto;

/**
 * 게시판 목록 정렬 (의뢰 5-1, 외주 8-1). 납기 정렬은 희망납기(외주는 납기예정) 기준이고, 납기가 지난 글은 맨 뒤로 보낸다.
 * 두 규칙 모두 피그마 설명 글상자에 "확인 필요"로 적힌 임시 기준이다 (2026-11-24, PM 확인 중).
 */
public enum PostSort {
	/** 최신순: 최근에 등록한 글 먼저 */
	LATEST,
	/** 납기 임박순: 납기가 가까운 글 먼저 */
	DELIVERY_ASC,
	/** 납기 여유순: 납기가 먼 글 먼저 */
	DELIVERY_DESC
}
