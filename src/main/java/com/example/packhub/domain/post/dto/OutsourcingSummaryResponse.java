package com.example.packhub.domain.post.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 외주 목록 카드 하나 (피그마 8-1: 제목 · 업체명 · 필요 공정 · 작업 규격 · 작업 물량 · 희망 납기일).
 * 카드의 "작업 규격"은 외주 표에 같은 이름의 칸이 없어 원단 목(fabricWidth)을 내린다 (2026-12-07, 기획 확인 필요).
 *
 * @param companyId   작성 업체 ID. 카드에서 업체 상세로 갈 때 쓴다
 * @param companyName 작성 업체의 업체명
 * @param favorited   로그인한 회원이 관심으로 저장했으면 true. 로그인하지 않았으면 false
 */
public record OutsourcingSummaryResponse(
	Long postId,
	String title,
	Long companyId,
	String companyName,
	String requiredProcess,
	String fabricWidth,
	String workQuantity,
	LocalDate desiredDeliveryDate,
	LocalDateTime createdAt,
	boolean favorited
) {

	/** 조회 쿼리에서 쓴다. favorited는 서비스에서 채운다 */
	public OutsourcingSummaryResponse(Long postId, String title, Long companyId, String companyName,
		String requiredProcess, String fabricWidth, String workQuantity, LocalDate desiredDeliveryDate,
		LocalDateTime createdAt) {
		this(postId, title, companyId, companyName, requiredProcess, fabricWidth, workQuantity, desiredDeliveryDate,
			createdAt, false);
	}

	public OutsourcingSummaryResponse withFavorited(boolean favorited) {
		return new OutsourcingSummaryResponse(postId, title, companyId, companyName, requiredProcess, fabricWidth,
			workQuantity, desiredDeliveryDate, createdAt, favorited);
	}
}
