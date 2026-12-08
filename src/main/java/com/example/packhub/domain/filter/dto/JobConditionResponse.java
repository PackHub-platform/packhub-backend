package com.example.packhub.domain.filter.dto;

import com.example.packhub.domain.filter.entity.JobCondition;

/** 화면에는 label을 보여 주고, 등록·검색 요청에는 code를 보낸다 */
public record JobConditionResponse(
	JobCondition code,
	String label
) {

	public static JobConditionResponse from(JobCondition condition) {
		return new JobConditionResponse(condition, condition.getLabel());
	}
}
