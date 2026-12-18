package com.example.packhub.domain.member.service;

import com.example.packhub.domain.file.entity.FilePurpose;
import com.example.packhub.domain.file.service.FileService;
import com.example.packhub.domain.file.service.FileUsageValidator;
import com.example.packhub.domain.member.dto.ProfileResponse;
import com.example.packhub.domain.member.dto.ProfileResponse.ProfileImageResponse;
import com.example.packhub.domain.member.dto.ProfileUpdateRequest;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberProfile;
import com.example.packhub.domain.member.repository.MemberProfileRepository;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 프로필 설정 (10-4). 로그인한 회원 누구나 쓴다. 이름은 Member에, 나머지는 MemberProfile에 저장한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProfileService {

	private final MemberRepository memberRepository;
	private final MemberProfileRepository memberProfileRepository;
	private final FileService fileService;
	private final FileUsageValidator fileUsageValidator;

	public ProfileResponse getMyProfile(Long memberId) {
		Member member = getMember(memberId);
		MemberProfile profile = memberProfileRepository.findById(memberId).orElse(null);
		return ProfileResponse.of(member, profile, findImage(profile));
	}

	/**
	 * 화면의 모든 칸으로 바꾼다. 처음 저장하면 프로필 행을 만든다 (동시에 두 번 보내도 행은 하나).
	 * 사진은 내가 profile-image 용도로 올린 파일만 된다 (남의 파일 403, 다른 용도 400, 없는 파일 404).
	 */
	@Transactional
	public ProfileResponse updateMyProfile(Long memberId, ProfileUpdateRequest request) {
		Member member = getMember(memberId);
		if (request.profileImageFileId() != null) {
			fileUsageValidator.validate(memberId, FilePurpose.PROFILE_IMAGE, List.of(request.profileImageFileId()));
		}
		member.changeName(request.name().strip());
		memberProfileRepository.insertIfAbsent(memberId);
		MemberProfile profile = memberProfileRepository.findForUpdateByMemberId(memberId).orElseThrow();
		profile.update(request.trimmedNickname(), request.profileImageFileId(), request.trimmedRegion(),
			Boolean.TRUE.equals(request.isNamePublic()), Boolean.TRUE.equals(request.isRegionPublic()));
		return ProfileResponse.of(member, profile, findImage(profile));
	}

	private Member getMember(Long memberId) {
		return memberRepository.findById(memberId)
			.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
	}

	private ProfileImageResponse findImage(MemberProfile profile) {
		if (profile == null || profile.getProfileImageFileId() == null) {
			return null;
		}
		return fileService.findFiles(List.of(profile.getProfileImageFileId())).stream()
			.findFirst()
			.map(file -> new ProfileImageResponse(file.getFileId(), fileService.viewUrl(file.getStorageKey())))
			.orElse(null);
	}
}
