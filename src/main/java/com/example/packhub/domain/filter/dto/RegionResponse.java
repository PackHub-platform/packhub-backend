package com.example.packhub.domain.filter.dto;

import com.example.packhub.domain.filter.entity.Region;

/** 화면에는 label을 보여 주고, 등록·검색 요청에는 code를 보낸다. areas는 권역에 들어가는 시·군·구 안내 */
public record RegionResponse(
	Region code,
	String label,
	String areas
) {

	public static RegionResponse from(Region region) {
		return new RegionResponse(region, region.getLabel(), region.getAreas());
	}
}
