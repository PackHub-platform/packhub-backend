package com.example.packhub.domain.admin.dto;

import com.example.packhub.domain.member.entity.MemberStatus;
import com.example.packhub.domain.member.entity.MemberType;
import java.time.LocalDateTime;

/**
 * 관리자 회원 통합 관리 팝업 (15-2 일반회원, 15-3 기업회원).
 *
 * @param companyName 업체명. 업체를 등록하지 않았거나 삭제됐으면 null (일반회원도 null)
 * @param memo        가장 최근에 저장한 변경 사유. 없으면 null. 팝업의 사유 칸에 채운다
 */
public record AdminMemberDetailResponse(
	Long memberId,
	MemberType memberType,
	String name,
	String companyName,
	MemberStatus status,
	Memo memo
) {

	/** @param updatedByName 마지막으로 저장한 관리자의 이름 */
	public record Memo(String content, LocalDateTime updatedAt, String updatedByName) {
	}
}
