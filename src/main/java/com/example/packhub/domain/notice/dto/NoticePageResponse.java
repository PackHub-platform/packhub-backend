package com.example.packhub.domain.notice.dto;

import java.util.List;
import org.springframework.data.domain.Page;

/**
 * 공지 목록 응답 (사용자·관리자 공용). 번호로 페이지를 넘긴다.
 *
 * @param page          지금 페이지 번호, 1부터 시작
 * @param totalElements 전체 공지 수
 * @param totalPages    전체 페이지 수
 */
public record NoticePageResponse<T>(
	List<T> content,
	int page,
	int size,
	long totalElements,
	int totalPages
) {

	public static <T> NoticePageResponse<T> of(Page<T> page) {
		return new NoticePageResponse<>(page.getContent(), page.getNumber() + 1, page.getSize(),
			page.getTotalElements(), page.getTotalPages());
	}
}
