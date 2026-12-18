package com.example.packhub.domain.post.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 중고장터 전용 정보 (Post와 1:1, 팔기·사기 공용, 피그마 7-3-a·7-4-a). 팔기와 사기는 Post.postType으로 나눈다.
 * 먼저 저장한 Post의 postId를 그대로 PK로 쓴다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostTrade {

	@Id
	private Long postId;

	/** 팔기는 판매가격, 사기는 희망가격(원). 무료나눔은 0 */
	private Long price;

	/** 품질 (예: 정상 작동 · 사용감 있음) */
	@Column(length = 100)
	private String itemCondition;

	/** 수량. 단위가 제각각이라 글자다 (예: 1대) */
	@Column(length = 50)
	private String quantity;

	@Column(length = 100)
	private String tradeRegion;

	@Column(length = 100)
	private String tradeMethod;

	@Column(length = 200)
	private String tradeTerms;

	/** 제품확인 */
	@Column(length = 200)
	private String inspection;

	@Column(length = 200)
	private String shippingTerms;

	@Builder
	private PostTrade(Long postId, Long price, String itemCondition, String quantity, String tradeRegion,
		String tradeMethod, String tradeTerms, String inspection, String shippingTerms) {
		this.postId = postId;
		this.price = price;
		this.itemCondition = itemCondition;
		this.quantity = quantity;
		this.tradeRegion = tradeRegion;
		this.tradeMethod = tradeMethod;
		this.tradeTerms = tradeTerms;
		this.inspection = inspection;
		this.shippingTerms = shippingTerms;
	}

	/** 수정. 같은 글(postId)의 중고장터 정보를 source 값으로 모두 바꾼다 */
	public void update(PostTrade source) {
		this.price = source.price;
		this.itemCondition = source.itemCondition;
		this.quantity = source.quantity;
		this.tradeRegion = source.tradeRegion;
		this.tradeMethod = source.tradeMethod;
		this.tradeTerms = source.tradeTerms;
		this.inspection = source.inspection;
		this.shippingTerms = source.shippingTerms;
	}
}
