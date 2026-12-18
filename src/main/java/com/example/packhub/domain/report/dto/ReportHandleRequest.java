package com.example.packhub.domain.report.dto;

import com.example.packhub.domain.report.entity.ReportAction;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 관리자 신고 처리 (15-5).
 *
 * @param action    NONE(정상), HIDE(숨김), DELETE(삭제)
 * @param adminMemo 처리 메모. 선택, 1,000자까지
 */
public record ReportHandleRequest(
	@NotNull ReportAction action,
	@Size(max = 1_000) String adminMemo
) {
}
