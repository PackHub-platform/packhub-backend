package com.example.packhub.domain.filter.dto;

import com.example.packhub.domain.filter.entity.ProductionCondition;

/** 화면에는 label을 보여 주고, 등록·검색 요청에는 code를 보낸다 */
public record ProductionConditionResponse(
	ProductionCondition code,
	String label
) {

	public static ProductionConditionResponse from(ProductionCondition condition) {
		return new ProductionConditionResponse(condition, condition.getLabel());
	}
}
