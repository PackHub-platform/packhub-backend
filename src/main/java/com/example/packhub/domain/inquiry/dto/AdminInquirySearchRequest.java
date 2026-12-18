package com.example.packhub.domain.inquiry.dto;

import com.example.packhub.domain.inquiry.entity.InquiryStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * 관리자 문의 목록 조회 조건 (쿼리 파라미터). 모두 선택이다.
 *
 * @param keyword 검색어. 제목이나 내용에 포함되면 찾는다
 * @param status  처리 상태(WAITING, ANSWERED). 보내지 않으면 전체
 * @param page    페이지 번호, 1부터 시작 (기본 1, 최대 100000)
 * @param size    한 페이지의 개수 (기본 10, 최대 50)
 */
public record AdminInquirySearchRequest(
	@Size(max = 50) String keyword,
	InquiryStatus status,
	@Min(1) @Max(MAX_PAGE) Integer page,
	@Min(1) @Max(50) Integer size
) {

	private static final int MAX_PAGE = 100_000;
	private static final int DEFAULT_SIZE = 10;

	public AdminInquirySearchRequest {
		keyword = (keyword == null || keyword.isBlank()) ? null : keyword.strip();
		page = page == null ? 1 : page;
		size = size == null ? DEFAULT_SIZE : size;
	}
}
