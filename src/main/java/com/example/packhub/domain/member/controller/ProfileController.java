package com.example.packhub.domain.member.controller;

import com.example.packhub.domain.member.dto.ProfileResponse;
import com.example.packhub.domain.member.dto.ProfileUpdateRequest;
import com.example.packhub.domain.member.service.ProfileService;
import com.example.packhub.global.common.ApiResponse;
import com.example.packhub.global.security.CurrentMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "회원")
@RestController
@RequestMapping("/api/v1/members/me/profile")
@RequiredArgsConstructor
public class ProfileController {

	private final ProfileService profileService;

	@Operation(summary = "내 프로필 조회 (10-4)",
		description = "로그인한 회원 누구나 조회한다. 저장한 적 없으면 닉네임·지역·사진은 null, 공개 여부는 false다. "
			+ "profileImage가 null이면 기본 프로필을 보여 준다. profileImage.url은 1시간 동안만 열린다.")
	@GetMapping
	public ApiResponse<ProfileResponse> getMyProfile(@CurrentMember Long memberId) {
		return ApiResponse.ok(profileService.getMyProfile(memberId));
	}

	@Operation(summary = "내 프로필 저장 (10-4)",
		description = "화면의 모든 칸을 한 번에 보낸다. name은 필수(최대 50자)이고, 바꾸면 게시글 연락처·채팅 상대 이름도 바뀐다. "
			+ "nickname(최대 30자)·region(최대 50자)·profileImageFileId는 비우면 지운다. "
			+ "사진은 먼저 purpose=PROFILE_IMAGE로 올린다(JPG·PNG, 최대 5MB). "
			+ "isNamePublic·isRegionPublic을 보내지 않으면 비공개(false)로 저장한다.")
	@PutMapping
	public ApiResponse<ProfileResponse> updateMyProfile(@CurrentMember Long memberId,
		@Valid @RequestBody ProfileUpdateRequest request) {
		return ApiResponse.ok(profileService.updateMyProfile(memberId, request));
	}
}
