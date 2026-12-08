package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.post.entity.PostStatus;
import java.time.LocalDateTime;

/**
 * 중고장터 목록 카드 하나 (피그마 7-1: 상태 배지 · 대표 사진 · 품질 · 제목 · 가격 · 지역).
 * 목록에는 거래중(OPEN)과 판매완료(CLOSED)가 같이 나와서 status로 배지를 그린다 (2026-12-07 결정).
 *
 * @param status        OPEN = 거래중, CLOSED = 판매완료(구매 탭은 구매완료)
 * @param itemCondition 품질 글 (카드 위쪽 작은 글자)
 * @param thumbnailUrl  첫 번째 상품 사진의 조회 주소 (1시간 유효). 사진이 없으면 null
 * @param favorited     로그인한 회원이 관심으로 저장했으면 true. 로그인하지 않았으면 false
 */
public record TradeSummaryResponse(
	Long postId,
	String title,
	PostStatus status,
	String itemCondition,
	Long price,
	String tradeRegion,
	String thumbnailUrl,
	LocalDateTime createdAt,
	boolean favorited
) {

	/** 조회 쿼리에서 쓴다. 대표 사진과 favorited는 서비스에서 채운다 */
	public TradeSummaryResponse(Long postId, String title, PostStatus status, String itemCondition, Long price,
		String tradeRegion, LocalDateTime createdAt) {
		this(postId, title, status, itemCondition, price, tradeRegion, null, createdAt, false);
	}

	public TradeSummaryResponse with(String thumbnailUrl, boolean favorited) {
		return new TradeSummaryResponse(postId, title, status, itemCondition, price, tradeRegion, thumbnailUrl,
			createdAt, favorited);
	}
}
