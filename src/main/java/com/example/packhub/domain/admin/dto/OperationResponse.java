package com.example.packhub.domain.admin.dto;

import com.example.packhub.domain.post.entity.PostType;
import java.time.LocalDateTime;

/**
 * 운영 관리 목록의 한 줄 (15-4).
 *
 * @param id       유형별 ID (reportId, inquiryId, noticeId, postId). 처리 팝업·API에 그대로 쓴다
 * @param title    제목. 신고는 "{사유} 신고"
 * @param status   유형별 상태: 신고 PENDING·RESOLVED·REJECTED, 문의 WAITING·ANSWERED, 공지 PUBLISHED·HIDDEN,
 *                 게시글 VISIBLE·HIDDEN
 * @param postType 게시글 종류 (게시글만, 나머지는 null). 유형 칸에 "의뢰하기" 등을 표시할 때 쓴다
 */
public record OperationResponse(
	OperationType type,
	Long id,
	String title,
	String status,
	PostType postType,
	LocalDateTime createdAt
) {
}
