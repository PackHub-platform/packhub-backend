package com.example.packhub.domain.subscription.dto;

import java.util.List;
import org.springframework.data.domain.Page;

/**
 * 결제 내역 목록 응답. 번호로 페이지를 넘긴다.
 *
 * @param page          지금 페이지 번호, 1부터 시작
 * @param totalElements 전체 결제 내역 수
 * @param totalPages    전체 페이지 수
 */
public record PaymentPageResponse(
	List<PaymentResponse> content,
	int page,
	int size,
	long totalElements,
	int totalPages
) {

	public static PaymentPageResponse of(Page<?> page, List<PaymentResponse> content) {
		return new PaymentPageResponse(content, page.getNumber() + 1, page.getSize(), page.getTotalElements(),
			page.getTotalPages());
	}
}
