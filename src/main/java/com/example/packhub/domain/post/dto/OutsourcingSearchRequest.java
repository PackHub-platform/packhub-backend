package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.company.entity.CertificationType;
import com.example.packhub.domain.filter.entity.ProductionCondition;
import com.example.packhub.domain.filter.entity.Region;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;

/**
 * 외주 목록 조회 조건 (쿼리 파라미터). 모두 선택이고, 보내지 않으면 기본값을 쓴다.
 * 업체 목록과 같은 규칙으로, 같은 필터 안에서 여러 개를 보내면 하나라도 맞으면 찾고(OR), 필터끼리는 모두 맞아야 한다(AND).
 *
 * @param keyword     검색어. 외주 제목·업체명 중 하나에 포함되면 찾는다
 * @param categoryIds 카테고리 ID 목록. 대분류면 그 아래 소분류 전체, 소분류면 그 소분류만 찾는다. 없으면 조건 없음
 * @param regions     필터 4 지역 권역 코드 목록. NATIONWIDE(전국)가 있으면 지역 조건 없음. 없으면 조건 없음
 * @param productionConditions 필터 3 제작·거래 조건 코드 목록. 없으면 조건 없음
 * @param certTypes   필터 5 인증 코드 목록. 없으면 조건 없음
 * @param sort        정렬 (기본 LATEST)
 * @param page        페이지 번호, 1부터 시작 (기본 1, 최대 100000)
 * @param size        한 페이지의 외주 수 (기본 24, 최대 50)
 */
public record OutsourcingSearchRequest(
	@Size(max = 50) String keyword,
	List<Long> categoryIds,
	List<Region> regions,
	List<ProductionCondition> productionConditions,
	List<CertificationType> certTypes,
	PostSort sort,
	@Min(1) @Max(MAX_PAGE) Integer page,
	@Min(1) @Max(50) Integer size
) {

	/** 이보다 큰 페이지 번호는 400. 건너뛸 행 수(page × size)가 int 범위를 넘으면 조회가 실패하기 때문에 막는다 */
	private static final int MAX_PAGE = 100_000;
	/** 피그마 8-1: 한 쪽에 24개(3열 × 8줄) */
	private static final int DEFAULT_SIZE = 24;

	public OutsourcingSearchRequest {
		keyword = (keyword == null || keyword.isBlank()) ? null : keyword.strip();
		// 빈 값(categoryIds=)은 null로 들어오므로 뺀다
		categoryIds = categoryIds == null ? List.of() : categoryIds.stream().filter(Objects::nonNull).toList();
		regions = regions == null ? List.of() : regions.stream().filter(Objects::nonNull).toList();
		productionConditions = productionConditions == null ? List.of()
			: productionConditions.stream().filter(Objects::nonNull).toList();
		certTypes = certTypes == null ? List.of() : certTypes.stream().filter(Objects::nonNull).toList();
		sort = sort == null ? PostSort.LATEST : sort;
		page = page == null ? 1 : page;
		size = size == null ? DEFAULT_SIZE : size;
	}
}
