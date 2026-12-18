package com.example.packhub.domain.inquiry.dto;

import java.util.List;
import org.springframework.data.domain.Page;

/**
 * 문의 목록 응답 (내 문의·관리자 공용). 번호로 페이지를 넘긴다.
 *
 * @param page          지금 페이지 번호, 1부터 시작
 * @param totalElements 전체 문의 수
 * @param totalPages    전체 페이지 수
 */
public record InquiryPageResponse(
	List<InquirySummaryResponse> content,
	int page,
	int size,
	long totalElements,
	int totalPages
) {

	public static InquiryPageResponse of(Page<InquirySummaryResponse> page) {
		return new InquiryPageResponse(page.getContent(), page.getNumber() + 1, page.getSize(),
			page.getTotalElements(), page.getTotalPages());
	}
}
