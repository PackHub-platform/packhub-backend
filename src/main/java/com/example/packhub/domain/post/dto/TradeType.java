package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.post.entity.PostType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 중고장터 탭 (피그마 7-1-a 판매 / 7-1-b 구매). API는 /api/v1/trades 하나이고 이 값으로 탭을 나눈다 (2026-12-07 결정).
 * DB에는 Post.postType(TRADE_SELL·TRADE_BUY)으로 저장한다.
 */
@Getter
@RequiredArgsConstructor
public enum TradeType {
	/** 팔기 */
	SELL(PostType.TRADE_SELL),
	/** 사기 */
	BUY(PostType.TRADE_BUY);

	private final PostType postType;

	/** 중고장터 글이 아니면 null */
	public static TradeType from(PostType postType) {
		for (TradeType type : values()) {
			if (type.postType == postType) {
				return type;
			}
		}
		return null;
	}
}
