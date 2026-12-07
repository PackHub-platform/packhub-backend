package com.example.packhub.domain.filter.dto;

import com.example.packhub.domain.filter.entity.TradeCondition;

/** 화면에는 label을 보여 주고, 등록·검색 요청에는 code를 보낸다 */
public record TradeConditionResponse(
	TradeCondition code,
	String label
) {

	public static TradeConditionResponse from(TradeCondition condition) {
		return new TradeConditionResponse(condition, condition.getLabel());
	}
}
