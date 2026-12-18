package com.example.packhub.domain.post.dto;

import java.util.List;
import org.springframework.data.domain.Page;

/**
 * 게시판 목록 응답. 번호로 페이지를 넘긴다 (업체 목록과 같은 규칙).
 * 게시판마다 카드 모양(T)만 다르고 페이지 정보는 같아서 제네릭으로 하나만 둔다.
 *
 * @param content       카드 목록. 의뢰는 RequestSummaryResponse, 외주는 OutsourcingSummaryResponse
 * @param page          지금 페이지 번호, 1부터 시작
 * @param totalElements 조건에 맞는 전체 글 수
 * @param totalPages    전체 페이지 수
 */
public record PostPageResponse<T>(
	List<T> content,
	int page,
	int size,
	long totalElements,
	int totalPages
) {

	public static <T> PostPageResponse<T> of(Page<T> page) {
		return new PostPageResponse<>(page.getContent(), page.getNumber() + 1, page.getSize(),
			page.getTotalElements(), page.getTotalPages());
	}
}
