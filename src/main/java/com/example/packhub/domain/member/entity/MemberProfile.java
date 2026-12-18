package com.example.packhub.domain.member.entity;

import com.example.packhub.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원 프로필 (10-4). 회원과 1:1이고, 처음 저장할 때 행이 생긴다 (행이 없으면 모두 비어 있고 비공개로 본다).
 * 이름은 Member에 있고 여기에는 없다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberProfile extends BaseTimeEntity {

	@Id
	private Long memberId;

	@Column(length = 30)
	private String nickname;

	/** 프로필 사진(profile-image 용도). 없으면 기본 프로필 */
	private Long profileImageFileId;

	@Column(length = 50)
	private String region;

	/** 이름 공개. 기본 비공개 */
	@Column(nullable = false)
	private boolean isNamePublic;

	/** 지역 공개. 기본 비공개 */
	@Column(nullable = false)
	private boolean isRegionPublic;

	public static MemberProfile create(Long memberId) {
		MemberProfile profile = new MemberProfile();
		profile.memberId = memberId;
		return profile;
	}

	/** 보낸 값으로 모두 바꾼다 (비운 칸은 지운다) */
	public void update(String nickname, Long profileImageFileId, String region, boolean isNamePublic,
		boolean isRegionPublic) {
		this.nickname = nickname;
		this.profileImageFileId = profileImageFileId;
		this.region = region;
		this.isNamePublic = isNamePublic;
		this.isRegionPublic = isRegionPublic;
	}
}
