package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.filter.entity.Region;
import com.example.packhub.domain.filter.entity.TradeCondition;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;

/**
 * 중고장터 목록 조회 조건 (쿼리 파라미터). tradeType 말고는 모두 선택이고, 보내지 않으면 기본값을 쓴다.
 * 같은 필터 안에서 여러 개를 보내면 하나라도 맞으면 찾고(OR), 필터끼리는 모두 맞아야 한다(AND). 의뢰와 같은 규칙이다.
 *
 * @param tradeType       SELL(판매 탭) 또는 BUY(구매 탭). 필수
 * @param keyword         검색어. 제목에 포함되면 찾는다 (일반회원 글은 업체명이 없어서 제목만 본다)
 * @param categoryIds     중고거래 분류 ID 목록. 대분류면 그 아래 소분류 전체를 찾는다. 없으면 조건 없음
 * @param regions         필터 4 지역 권역 코드 목록. NATIONWIDE(전국)가 있으면 지역 조건 없음. 없으면 조건 없음
 * @param tradeConditions 중고거래 필터 3 상품상태·거래조건 코드 목록. 없으면 조건 없음
 * @param sort            정렬 (기본 LATEST)
 * @param page            페이지 번호, 1부터 시작 (기본 1, 최대 100000)
 * @param size            한 페이지의 글 수 (기본 24, 최대 50)
 */
public record TradeSearchRequest(
	@NotNull TradeType tradeType,
	@Size(max = 50) String keyword,
	List<Long> categoryIds,
	List<Region> regions,
	List<TradeCondition> tradeConditions,
	TradeSort sort,
	@Min(1) @Max(MAX_PAGE) Integer page,
	@Min(1) @Max(50) Integer size
) {

	/** 이보다 큰 페이지 번호는 400. 건너뛸 행 수(page × size)가 int 범위를 넘으면 조회가 실패하기 때문에 막는다 */
	private static final int MAX_PAGE = 100_000;
	private static final int DEFAULT_SIZE = 24;

	public TradeSearchRequest {
		keyword = (keyword == null || keyword.isBlank()) ? null : keyword.strip();
		// 빈 값(categoryIds=)은 null로 들어오므로 뺀다
		categoryIds = categoryIds == null ? List.of() : categoryIds.stream().filter(Objects::nonNull).toList();
		regions = regions == null ? List.of() : regions.stream().filter(Objects::nonNull).toList();
		tradeConditions = tradeConditions == null ? List.of()
			: tradeConditions.stream().filter(Objects::nonNull).toList();
		sort = sort == null ? TradeSort.LATEST : sort;
		page = page == null ? 1 : page;
		size = size == null ? DEFAULT_SIZE : size;
	}
}
