package com.example.packhub.domain.post.dto;

/**
 * 중고장터 목록 정렬. 피그마 7-1은 의뢰에서 복사한 납기 정렬로 그려져 있는데 중고거래에는 납기가 없어서,
 * 최신순과 가격순으로 정했다 (2026-12-07 결정, 피그마 수정 필요).
 */
public enum TradeSort {
	/** 최신순: 최근에 등록한 글 먼저 */
	LATEST,
	/** 낮은 가격순 */
	PRICE_ASC,
	/** 높은 가격순 */
	PRICE_DESC
}
