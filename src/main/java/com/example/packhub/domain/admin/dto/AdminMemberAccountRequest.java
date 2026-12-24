package com.example.packhub.domain.admin.dto;

import com.example.packhub.domain.admin.entity.MemberAdminMemo;
import com.example.packhub.domain.member.entity.MemberStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 관리자 회원 팝업의 계정 관리 저장 (15-2·15-3).
 *
 * @param status 계정 상태. ACTIVE(정상), SUSPENDED(정지). WITHDRAWN(삭제)은 아직 지원하지 않는다
 * @param reason 변경 사유. 회원 메모에 덮어쓴다. 상태를 바꿀 때는 필수이고, 상태가 그대로면 비워서 메모를 지울 수 있다
 */
public record AdminMemberAccountRequest(
	@NotNull MemberStatus status,
	@Size(max = MemberAdminMemo.MAX_LENGTH) String reason
) {

	public AdminMemberAccountRequest {
		reason = (reason == null || reason.isBlank()) ? null : reason.strip();
	}
}
