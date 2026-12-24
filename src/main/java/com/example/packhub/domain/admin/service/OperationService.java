package com.example.packhub.domain.admin.service;

import com.example.packhub.domain.admin.dto.OperationPageResponse;
import com.example.packhub.domain.admin.dto.OperationResponse;
import com.example.packhub.domain.admin.dto.OperationSearchRequest;
import com.example.packhub.domain.admin.dto.OperationType;
import com.example.packhub.domain.admin.repository.OperationQueryRepository;
import com.example.packhub.domain.post.entity.PostType;
import com.example.packhub.domain.report.entity.ReportReason;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 운영 관리 목록 (15-4): 신고·문의·공지·게시글을 한 목록으로 최신 순 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OperationService {

	private final OperationQueryRepository operationQueryRepository;

	public OperationPageResponse getOperations(OperationSearchRequest request) {
		String keyword = likePattern(request.keyword());
		long total = operationQueryRepository.count(request.type(), keyword);
		int offset = (request.page() - 1) * request.size();
		List<OperationResponse> content = offset >= total ? List.of()
			: operationQueryRepository.search(request.type(), keyword, offset, request.size()).stream()
				.map(this::toResponse)
				.toList();
		int totalPages = (int) ((total + request.size() - 1) / request.size());
		return new OperationPageResponse(content, request.page(), request.size(), total, totalPages);
	}

	private OperationResponse toResponse(OperationQueryRepository.Row row) {
		String title = row.type() == OperationType.REPORT
			? ReportReason.valueOf(row.title()).getLabel() + " 신고"
			: row.title();
		return new OperationResponse(row.type(), row.id(), title, row.status(),
			row.postType() == null ? null : PostType.valueOf(row.postType()), row.createdAt());
	}

	private String likePattern(String keyword) {
		if (keyword == null) {
			return null;
		}
		return "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
	}
}
