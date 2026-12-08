package com.example.packhub.domain.filter.controller;

import com.example.packhub.domain.filter.dto.ProductionConditionResponse;
import com.example.packhub.domain.filter.dto.RegionResponse;
import com.example.packhub.domain.filter.entity.ProductionCondition;
import com.example.packhub.domain.filter.entity.Region;
import com.example.packhub.domain.filter.entity.JobCondition;
import com.example.packhub.domain.filter.entity.TradeCondition;
import com.example.packhub.domain.filter.dto.JobConditionResponse;
import com.example.packhub.domain.filter.dto.TradeConditionResponse;
import com.example.packhub.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 필터 통합 문서의 선택지 목록. 카테고리(필터 1·2)는 /api/v1/categories, 보유 인증(필터 5)은 /api/v1/certification-types */
@Tag(name = "필터 선택지")
@RestController
public class FilterOptionController {

	@Operation(summary = "지역 권역 목록 조회 (필터 4)",
		description = "업체·의뢰·외주·중고거래·구인구직에서 같이 쓰는 권역 목록. 문서 순서대로이고 로그인 없이 조회할 수 있다. "
			+ "NATIONWIDE(전국)는 지역 제한 없음이다.")
	@GetMapping("/api/v1/regions")
	public ApiResponse<List<RegionResponse>> getRegions() {
		return ApiResponse.ok(Arrays.stream(Region.values())
			.map(RegionResponse::from)
			.toList());
	}

	@Operation(summary = "제작·거래 조건 목록 조회 (필터 3)",
		description = "업체·의뢰·외주에서 같이 쓰는 제작·거래 조건 목록. 문서 순서대로이고 로그인 없이 조회할 수 있다.")
	@GetMapping("/api/v1/production-conditions")
	public ApiResponse<List<ProductionConditionResponse>> getProductionConditions() {
		return ApiResponse.ok(Arrays.stream(ProductionCondition.values())
			.map(ProductionConditionResponse::from)
			.toList());
	}

	@Operation(summary = "중고거래 상품상태·거래조건 목록 조회 (중고거래 필터 3)",
		description = "중고거래에서 쓰는 상품상태·거래조건 목록. 문서 순서대로이고 로그인 없이 조회할 수 있다.")
	@GetMapping("/api/v1/trade-conditions")
	public ApiResponse<List<TradeConditionResponse>> getTradeConditions() {
		return ApiResponse.ok(Arrays.stream(TradeCondition.values())
			.map(TradeConditionResponse::from)
			.toList());
	}

	@Operation(summary = "구인구직 추가조건 목록 조회 (구인구직 필터 3)",
		description = "구인구직에서 쓰는 추가조건(고용형태·근무형태·직급·복지) 목록. 문서 순서대로이고 로그인 없이 조회할 수 있다.")
	@GetMapping("/api/v1/job-conditions")
	public ApiResponse<List<JobConditionResponse>> getJobConditions() {
		return ApiResponse.ok(Arrays.stream(JobCondition.values())
			.map(JobConditionResponse::from)
			.toList());
	}
}
