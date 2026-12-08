package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.category.entity.CategoryDomain;
import com.example.packhub.domain.company.entity.CertificationType;
import com.example.packhub.domain.filter.entity.JobCondition;
import com.example.packhub.domain.filter.entity.ProductionCondition;
import com.example.packhub.domain.filter.entity.Region;
import com.example.packhub.domain.filter.entity.TradeCondition;
import java.util.List;

/**
 * 게시판(의뢰·외주·구인구직·중고장터) 등록·수정 요청이 공통으로 가지는 값.
 * 각 게시판의 요청 record가 이 인터페이스를 구현하면, 카테고리·필터·첨부 저장은 PostContentService 하나가 맡는다.
 * record의 칸 이름이 아래 메서드 이름과 같으면 따로 구현하지 않아도 된다 (record가 같은 이름의 메서드를 만들어 주기 때문).
 *
 * 게시판마다 쓰는 필터가 달라서, 모든 게시판에 있는 값만 추상 메서드로 두고 나머지는 "없음"을 기본값(default)으로 둔다.
 * 그 필터를 쓰는 게시판의 record만 같은 이름의 칸을 가져서 기본값을 덮어쓴다.
 * - 업체·의뢰·외주: productionConditions, certTypes (카테고리 COMMON)
 * - 중고장터: tradeConditions (카테고리 TRADE)
 * - 구인구직: jobConditions (카테고리 JOB)
 */
public interface PostContentRequest {

	/** 카테고리 소분류 ID 목록. 1개 이상 */
	List<Long> categoryIds();

	/** 첨부 파일 ID 목록. 목록 순서가 화면 순서다. 없으면 빈 배열 */
	List<Long> fileIds();

	/** 필터 4 지역 권역. 없으면 빈 배열 */
	List<Region> regions();

	/** 카테고리를 어느 목록에서 고르는지. 업체·의뢰·외주는 COMMON */
	default CategoryDomain categoryDomain() {
		return CategoryDomain.COMMON;
	}

	/** 업체·의뢰·외주 필터 3 제작·거래 조건. 쓰지 않는 게시판은 빈 배열 */
	default List<ProductionCondition> productionConditions() {
		return List.of();
	}

	/** 업체·의뢰·외주 필터 5 인증. 쓰지 않는 게시판은 빈 배열 */
	default List<CertificationType> certTypes() {
		return List.of();
	}

	/** 중고거래 필터 3 상품상태·거래조건. 쓰지 않는 게시판은 빈 배열 */
	default List<TradeCondition> tradeConditions() {
		return List.of();
	}

	/** 구인구직 필터 3 추가조건. 쓰지 않는 게시판은 빈 배열 */
	default List<JobCondition> jobConditions() {
		return List.of();
	}
}
