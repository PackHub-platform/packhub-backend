package com.example.packhub.domain.admin.dto;

import java.util.List;
import org.springframework.data.domain.Page;

/**
 * 관리자 회원 목록 응답. 번호로 페이지를 넘긴다.
 *
 * @param page          지금 페이지 번호, 1부터 시작
 * @param totalElements 조건에 맞는 전체 회원 수
 * @param totalPages    전체 페이지 수
 */
public record AdminMemberPageResponse(
	List<AdminMemberListItemResponse> content,
	int page,
	int size,
	long totalElements,
	int totalPages
) {

	public static AdminMemberPageResponse of(Page<AdminMemberListItemResponse> page) {
		return new AdminMemberPageResponse(page.getContent(), page.getNumber() + 1, page.getSize(),
			page.getTotalElements(), page.getTotalPages());
	}
}
