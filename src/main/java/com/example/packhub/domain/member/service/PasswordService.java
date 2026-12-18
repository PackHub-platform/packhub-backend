package com.example.packhub.domain.member.service;

import com.example.packhub.domain.member.dto.PasswordChangeRequest;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로그인한 회원의 비밀번호 변경 (10-5 계정 관리).
 * 로그인된 채 두고 간 기기나 새어 나간 토큰으로 비밀번호를 바꿔 주인을 내쫓지 못하게 현재 비밀번호를 확인한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PasswordService {

	private final MemberRepository memberRepository;
	private final PasswordEncoder passwordEncoder;
	private final RefreshTokenService refreshTokenService;

	/**
	 * 비밀번호를 바꾸고 이 계정의 Refresh Token을 모두 폐기한다 (지금 기기를 포함해 모든 기기 로그아웃, 새 비밀번호로 다시 로그인).
	 * 이미 받은 Access Token은 만료(최대 30분)까지 쓸 수 있다.
	 * 확인 칸이 다르면 400 PASSWORD_CONFIRM_MISMATCH, 현재 비밀번호가 틀리면 400 CURRENT_PASSWORD_MISMATCH,
	 * 현재와 같으면 400 SAME_AS_CURRENT_PASSWORD.
	 */
	@Transactional
	public void changePassword(Long memberId, PasswordChangeRequest request) {
		if (!request.newPassword().equals(request.newPasswordConfirm())) {
			throw new BusinessException(ErrorCode.PASSWORD_CONFIRM_MISMATCH);
		}
		Member member = memberRepository.findById(memberId)
			.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
		if (!passwordEncoder.matches(request.currentPassword(), member.getPassword())) {
			throw new BusinessException(ErrorCode.CURRENT_PASSWORD_MISMATCH);
		}
		if (passwordEncoder.matches(request.newPassword(), member.getPassword())) {
			throw new BusinessException(ErrorCode.SAME_AS_CURRENT_PASSWORD);
		}
		member.changePassword(passwordEncoder.encode(request.newPassword()));
		refreshTokenService.revokeAll(memberId);
	}
}
