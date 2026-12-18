package com.example.packhub.domain.report.dto;

import java.util.List;
import org.springframework.data.domain.Page;

/**
 * 관리자 신고 목록 응답. 번호로 페이지를 넘긴다.
 *
 * @param page          지금 페이지 번호, 1부터 시작
 * @param totalElements 전체 신고 수
 * @param totalPages    전체 페이지 수
 */
public record ReportPageResponse(
	List<ReportSummaryResponse> content,
	int page,
	int size,
	long totalElements,
	int totalPages
) {

	public static ReportPageResponse of(Page<ReportSummaryResponse> page) {
		return new ReportPageResponse(page.getContent(), page.getNumber() + 1, page.getSize(),
			page.getTotalElements(), page.getTotalPages());
	}
}
