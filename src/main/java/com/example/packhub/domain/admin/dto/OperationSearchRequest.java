package com.example.packhub.domain.admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * 관리자 운영 관리 목록 조회 조건 (쿼리 파라미터). 모두 선택이다.
 *
 * @param type    유형. 보내지 않으면 전체
 * @param keyword 검색어. 제목에 포함되면 찾는다 (신고는 대상 스냅샷 "중고거래 / 제목")
 * @param page    페이지 번호, 1부터 시작 (기본 1, 최대 100000)
 * @param size    한 페이지의 개수 (기본 10, 최대 50)
 */
public record OperationSearchRequest(
	OperationType type,
	@Size(max = 50) String keyword,
	@Min(1) @Max(MAX_PAGE) Integer page,
	@Min(1) @Max(50) Integer size
) {

	private static final int MAX_PAGE = 100_000;
	private static final int DEFAULT_SIZE = 10;

	public OperationSearchRequest {
		keyword = (keyword == null || keyword.isBlank()) ? null : keyword.strip();
		page = page == null ? 1 : page;
		size = size == null ? DEFAULT_SIZE : size;
	}
}
