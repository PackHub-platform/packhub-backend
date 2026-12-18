package com.example.packhub.domain.member.service;

import com.example.packhub.domain.member.dto.FindIdResponse;
import com.example.packhub.domain.member.dto.PasswordResetRequest;
import com.example.packhub.domain.member.dto.PasswordResetResponse;
import com.example.packhub.domain.member.dto.PasswordResetTokenResponse;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberStatus;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.verification.dto.VerificationSendResponse;
import com.example.packhub.domain.verification.entity.VerificationChannel;
import com.example.packhub.domain.verification.entity.VerificationCode;
import com.example.packhub.domain.verification.entity.VerificationPurpose;
import com.example.packhub.domain.verification.service.VerificationService;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 아이디 찾기·비밀번호 재설정 (2-2).
 * - 아이디 찾기: 가입한 휴대폰 번호로 인증 → 그 번호의 로그인 이메일을 보여 준다
 * - 비밀번호 재설정: 가입한 이메일로 인증 → 1회용 재설정 토큰 → 토큰과 새 비밀번호로 변경, 모든 기기 로그아웃
 * 탈퇴한 회원은 이메일·번호가 가려져 있어 찾을 수 없다. 정지된 회원도 찾고 바꿀 수 있지만 로그인은 계속 막힌다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccountRecoveryService {

	private final VerificationService verificationService;
	private final MemberRepository memberRepository;
	private final PasswordEncoder passwordEncoder;
	private final RefreshTokenService refreshTokenService;

	/** 아이디 찾기 인증번호 발송. 가입하지 않은 번호에도 보낸다 (결과에서 "가입된 계정 없음"을 보여 준다) */
	@Transactional
	public VerificationSendResponse sendFindIdCode(String phone) {
		return verificationService.send(VerificationChannel.PHONE, phone, VerificationPurpose.FIND_ID);
	}

	/** 인증번호가 맞으면 이 번호로 가입한 계정의 이메일을 준다. 없으면 found=false */
	@Transactional(noRollbackFor = BusinessException.class)
	public FindIdResponse findId(String phone, String code) {
		verificationService.confirm(VerificationChannel.PHONE, phone, VerificationPurpose.FIND_ID, code);
		return findActive(memberRepository.findByPhone(phone))
			.map(FindIdResponse::of)
			.orElseGet(FindIdResponse::notFound);
	}

	/** 비밀번호 재설정 인증번호 발송. 가입하지 않은 이메일이면 404 MEMBER_NOT_FOUND */
	@Transactional
	public VerificationSendResponse sendResetCode(String email) {
		findActive(memberRepository.findByEmail(email))
			.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
		return verificationService.send(VerificationChannel.EMAIL, email, VerificationPurpose.RESET_PASSWORD);
	}

	/** 인증번호가 맞으면 1회용 재설정 토큰(10분 유효)을 준다 */
	@Transactional(noRollbackFor = BusinessException.class)
	public PasswordResetTokenResponse issueResetToken(String email, String code) {
		VerificationCode verified = verificationService.confirm(VerificationChannel.EMAIL, email,
			VerificationPurpose.RESET_PASSWORD, code);
		String token = verificationService.issueResetToken(verified);
		return new PasswordResetTokenResponse(email, token,
			verified.getVerifiedAt().plusMinutes(VerificationService.RESET_TOKEN_VALID_MINUTES));
	}

	/**
	 * 토큰을 한 번 쓰고 비밀번호를 바꾼다. 바꾸면 이 계정의 Refresh Token을 모두 폐기한다 (모든 기기 로그아웃).
	 * 이미 받은 Access Token은 만료(최대 30분)까지 쓸 수 있다.
	 * 확인 칸이 다르면 400 PASSWORD_CONFIRM_MISMATCH, 토큰이 없거나 지났거나 이미 썼으면 400 INVALID_PASSWORD_RESET_TOKEN.
	 */
	@Transactional
	public PasswordResetResponse resetPassword(PasswordResetRequest request) {
		if (!request.newPassword().equals(request.newPasswordConfirm())) {
			throw new BusinessException(ErrorCode.PASSWORD_CONFIRM_MISMATCH);
		}
		String email = verificationService.consumeResetToken(request.resetToken());
		Member member = findActive(memberRepository.findByEmail(email))
			.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_PASSWORD_RESET_TOKEN));
		member.changePassword(passwordEncoder.encode(request.newPassword()));
		refreshTokenService.revokeAll(member.getMemberId());
		return new PasswordResetResponse(email);
	}

	private static Optional<Member> findActive(Optional<Member> member) {
		return member.filter(found -> found.getStatus() != MemberStatus.WITHDRAWN);
	}
}
