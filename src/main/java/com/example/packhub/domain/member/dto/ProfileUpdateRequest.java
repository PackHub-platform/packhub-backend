package com.example.packhub.domain.member.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 프로필 설정 저장 (10-4). 화면의 모든 칸을 한 번에 보낸다. 비운 칸(null·빈 글자)은 지운다.
 * 공개 여부를 보내지 않으면 비공개(false)로 저장한다.
 */
public record ProfileUpdateRequest(
	@Schema(description = "이름(실명). 게시글 연락처·채팅 상대 이름도 바뀐다", example = "김건형")
	@NotBlank @Size(max = 50) String name,
	@Schema(description = "닉네임, 최대 30자", example = "포장러버") @Size(max = 30) String nickname,
	@Schema(description = "지역, 최대 50자", example = "경기 파주시") @Size(max = 50) String region,
	@Schema(description = "프로필 사진. purpose=PROFILE_IMAGE로 올린 파일 번호. 비우면 기본 프로필", example = "12")
	Long profileImageFileId,
	@Schema(description = "이름 공개", example = "false") Boolean isNamePublic,
	@Schema(description = "지역 공개", example = "true") Boolean isRegionPublic
) {

	public String trimmedNickname() {
		return blankToNull(nickname);
	}

	public String trimmedRegion() {
		return blankToNull(region);
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}
}
