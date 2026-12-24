package com.example.packhub.domain.admin.entity;

import com.example.packhub.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 관리자 회원 관리 팝업의 변경 사유 (15-2·15-3). 회원당 하나이고 저장할 때마다 덮어쓴다.
 * 팝업을 다시 열면 이 값이 사유 칸에 채워진다 (2026-12-20 대표님 결정).
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberAdminMemo extends BaseTimeEntity {

	public static final int MAX_LENGTH = 500;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long memberAdminMemoId;

	@Column(nullable = false, unique = true)
	private Long memberId;

	@Column(nullable = false, length = MAX_LENGTH)
	private String memo;

	/** 마지막으로 저장한 관리자의 memberId */
	@Column(nullable = false)
	private Long updatedBy;

	public static MemberAdminMemo write(Long memberId, String memo, Long adminId) {
		MemberAdminMemo adminMemo = new MemberAdminMemo();
		adminMemo.memberId = memberId;
		adminMemo.memo = memo;
		adminMemo.updatedBy = adminId;
		return adminMemo;
	}

	public void overwrite(String memo, Long adminId) {
		this.memo = memo;
		this.updatedBy = adminId;
	}
}
