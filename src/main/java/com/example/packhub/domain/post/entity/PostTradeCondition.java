package com.example.packhub.domain.post.entity;

import com.example.packhub.domain.filter.entity.TradeCondition;
import com.example.packhub.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 중고거래 글의 상품상태·거래조건(중고거래 필터 3). 고른 값마다 한 행이고, 같은 글에 같은 값은 한 번만 저장한다 (UNIQUE).
 * 저장한 순서(행 번호 순서)가 등록할 때 보낸 순서다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostTradeCondition extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long postTradeConditionId;

	@Column(nullable = false)
	private Long postId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private TradeCondition tradeCondition;

	public static PostTradeCondition of(Long postId, TradeCondition tradeCondition) {
		PostTradeCondition entity = new PostTradeCondition();
		entity.postId = postId;
		entity.tradeCondition = tradeCondition;
		return entity;
	}
}
