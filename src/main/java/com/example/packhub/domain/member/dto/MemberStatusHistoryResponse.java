package com.example.packhub.domain.member.dto;

import com.example.packhub.domain.member.entity.MemberStatus;
import com.example.packhub.domain.member.entity.MemberStatusHistory;
import java.time.LocalDateTime;

/**
 * 회원 상태 변경 이력 한 줄 (15-2·15-3 관리 화면).
 *
 * @param changedBy 처리한 관리자의 memberId
 */
public record MemberStatusHistoryResponse(
	Long memberStatusHistoryId,
	MemberStatus fromStatus,
	MemberStatus toStatus,
	String reason,
	Long changedBy,
	LocalDateTime changedAt
) {

	public static MemberStatusHistoryResponse from(MemberStatusHistory history) {
		return new MemberStatusHistoryResponse(history.getMemberStatusHistoryId(), history.getFromStatus(),
			history.getToStatus(), history.getReason(), history.getChangedBy(), history.getCreatedAt());
	}
}
