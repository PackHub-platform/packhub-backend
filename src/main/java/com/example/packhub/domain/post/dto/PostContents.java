package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.company.dto.CertificationTypeResponse;
import com.example.packhub.domain.filter.dto.JobConditionResponse;
import com.example.packhub.domain.filter.dto.ProductionConditionResponse;
import com.example.packhub.domain.filter.dto.RegionResponse;
import com.example.packhub.domain.filter.dto.TradeConditionResponse;
import java.util.List;

/**
 * 상세 화면에서 게시판과 상관없이 똑같이 붙는 값 묶음. PostContentService.read가 만든다.
 *
 * @param categories           고른 소분류와 그 대분류. 등록할 때 보낸 순서대로다
 * @param regions              필터 4 지역 권역. 고른 순서대로다
 * @param productionConditions 필터 3 제작·거래 조건. 고른 순서대로다
 * @param certifications       필터 5 인증. 고른 순서대로다
 * @param tradeConditions      중고거래 필터 3 상품상태·거래조건. 고른 순서대로다
 * @param jobConditions        구인구직 필터 3 추가조건. 고른 순서대로다
 * @param attachments          첨부. 화면 순서대로이고 지워진 파일은 빠진다
 */
public record PostContents(
	List<PostCategoryResponse> categories,
	List<RegionResponse> regions,
	List<ProductionConditionResponse> productionConditions,
	List<CertificationTypeResponse> certifications,
	List<TradeConditionResponse> tradeConditions,
	List<JobConditionResponse> jobConditions,
	List<PostAttachmentResponse> attachments
) {
}
