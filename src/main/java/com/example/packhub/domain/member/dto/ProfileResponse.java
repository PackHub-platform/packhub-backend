package com.example.packhub.domain.member.dto;

import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberProfile;

/**
 * 내 프로필 (10-4). 저장한 적 없으면 닉네임·지역·사진은 null, 공개 여부는 false다.
 *
 * @param profileImage 프로필 사진. 없으면 null(기본 프로필). url은 1시간 동안만 열린다
 */
public record ProfileResponse(
	Long memberId,
	String name,
	String nickname,
	String region,
	ProfileImageResponse profileImage,
	boolean isNamePublic,
	boolean isRegionPublic
) {

	public record ProfileImageResponse(Long fileId, String url) {
	}

	/** @param profile 저장한 적 없으면 null */
	public static ProfileResponse of(Member member, MemberProfile profile, ProfileImageResponse image) {
		if (profile == null) {
			return new ProfileResponse(member.getMemberId(), member.getName(), null, null, null, false, false);
		}
		return new ProfileResponse(member.getMemberId(), member.getName(), profile.getNickname(), profile.getRegion(),
			image, profile.isNamePublic(), profile.isRegionPublic());
	}
}
