package com.example.packhub.domain.member.entity;

import com.example.packhub.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 관리자가 회원 상태를 바꾼 기록 (정지·해제). 바꿀 때마다 한 행이고 고치거나 지우지 않는다.
 * "왜 정지됐나요" 문의와 15-2·15-3 관리 화면의 이력에 쓴다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberStatusHistory extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long memberStatusHistoryId;

	@Column(nullable = false)
	private Long memberId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private MemberStatus fromStatus;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private MemberStatus toStatus;

	@Column(nullable = false, length = 500)
	private String reason;

	/** 처리한 관리자의 memberId */
	@Column(nullable = false)
	private Long changedBy;

	public static MemberStatusHistory of(Long memberId, MemberStatus fromStatus, MemberStatus toStatus, String reason,
		Long changedBy) {
		MemberStatusHistory history = new MemberStatusHistory();
		history.memberId = memberId;
		history.fromStatus = fromStatus;
		history.toStatus = toStatus;
		history.reason = reason;
		history.changedBy = changedBy;
		return history;
	}
}
