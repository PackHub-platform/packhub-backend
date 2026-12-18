package com.example.packhub.domain.verification.service;

import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.verification.dto.VerificationConfirmResponse;
import com.example.packhub.domain.verification.dto.VerificationSendResponse;
import com.example.packhub.domain.verification.entity.VerificationChannel;
import com.example.packhub.domain.verification.entity.VerificationCode;
import com.example.packhub.domain.verification.entity.VerificationPurpose;
import com.example.packhub.domain.verification.repository.VerificationCodeRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이메일·휴대폰 인증번호. 6자리, 5분 유효, 60초 뒤 재발송, 5회 틀리면 다시 발송. 저장소는 MySQL(VerificationCode)이다 (2026-11-24 결정).
 * 용도(VerificationPurpose)마다 따로 찾는다.
 * - 가입(1-3): 인증을 마치면 30분 안에 가입해야 한다. 이미 가입된 값이면 보내지 않는다
 * - 아이디 찾기·비밀번호 재설정(2-2): 가입 여부는 부르는 쪽(AccountRecoveryService)이 판단한다.
 *   한 번 인증을 마친 번호는 다시 확인할 수 없고, 다시 받아야 한다
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VerificationService {

	private static final long EXPIRES_MINUTES = 5;
	private static final long RESEND_SECONDS = 60;
	private static final long VERIFIED_VALID_MINUTES = 30;
	/** 비밀번호 재설정 토큰은 인증한 뒤 이만큼 유효하다 */
	public static final long RESET_TOKEN_VALID_MINUTES = 10;
	private static final SecureRandom RANDOM = new SecureRandom();

	private final VerificationCodeRepository verificationCodeRepository;
	private final MemberRepository memberRepository;
	private final VerificationCodeSender sender;

	/**
	 * 로컬·개발 서버에서만 true. 발송 응답에 인증번호를 같이 넣는다.
	 * 비밀번호 재설정은 켜져 있어도 넣지 않는다. 넣으면 공개된 dev 서버에서 이메일만 알면 남의 비밀번호를 바꿀 수 있다
	 * (재설정은 메일이 실제로 간다)
	 */
	@Value("${packhub.verification.expose-code:false}")
	private boolean exposeCode;

	/**
	 * 인증번호를 새로 만들어 보낸다. 이미 가입된 이메일·번호면 409, 60초 안에 다시 요청하면 429
	 * VERIFICATION_RESEND_TOO_EARLY.
	 */
	@Transactional
	public VerificationSendResponse send(VerificationChannel channel, String target) {
		checkNotRegistered(channel, target);
		return send(channel, target, VerificationPurpose.SIGNUP);
	}

	/**
	 * 용도를 정해 인증번호를 보낸다. 가입 여부는 검사하지 않는다 (아이디 찾기·비밀번호 재설정에서 부른다).
	 * 60초 안에 같은 용도로 다시 요청하면 429 VERIFICATION_RESEND_TOO_EARLY.
	 */
	@Transactional
	public VerificationSendResponse send(VerificationChannel channel, String target, VerificationPurpose purpose) {
		LocalDateTime now = LocalDateTime.now();
		findLatest(channel, target, purpose).ifPresent(latest -> {
			if (now.isBefore(latest.getCreatedAt().plusSeconds(RESEND_SECONDS))) {
				throw new BusinessException(ErrorCode.VERIFICATION_RESEND_TOO_EARLY);
			}
		});

		String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
		VerificationCode saved = verificationCodeRepository.save(
			VerificationCode.issue(channel, target, purpose, hash(code), now.plusMinutes(EXPIRES_MINUTES)));
		sender.send(channel, target, code, purpose);
		return new VerificationSendResponse(target, saved.getExpiresAt(), now.plusSeconds(RESEND_SECONDS),
			exposeCode && purpose != VerificationPurpose.RESET_PASSWORD ? code : null);
	}

	/**
	 * 가장 최근에 보낸 인증번호와 맞춰 본다. 틀린 횟수는 에러를 돌려줘도 저장해야 해서 BusinessException에 되돌리지 않는다.
	 * 발송 기록이 없으면 404, 5회 틀렸으면 429, 5분이 지났으면 400 EXPIRED, 틀리면 400 MISMATCH.
	 */
	@Transactional(noRollbackFor = BusinessException.class)
	public VerificationConfirmResponse confirm(VerificationChannel channel, String target, String code) {
		VerificationCode latest = verificationCodeRepository
			.findLatestForUpdate(channel, target, VerificationPurpose.SIGNUP)
			.orElseThrow(() -> new BusinessException(ErrorCode.VERIFICATION_NOT_FOUND));
		LocalDateTime now = LocalDateTime.now();
		if (latest.isVerified()) {
			return new VerificationConfirmResponse(target, true, latest.getVerifiedAt());
		}
		verify(latest, code, now);
		return new VerificationConfirmResponse(target, true, now);
	}

	/**
	 * 아이디 찾기·비밀번호 재설정용 확인. 가입용과 달리 이미 인증을 마친 번호는 다시 쓸 수 없다
	 * (400 VERIFICATION_ALREADY_USED, 인증번호를 다시 받아야 한다). 실패 규칙은 가입용과 같다.
	 *
	 * @return 인증을 마친 인증번호 행 (비밀번호 재설정은 여기에 토큰을 붙인다)
	 */
	@Transactional(noRollbackFor = BusinessException.class)
	public VerificationCode confirm(VerificationChannel channel, String target, VerificationPurpose purpose,
		String code) {
		VerificationCode latest = verificationCodeRepository.findLatestForUpdate(channel, target, purpose)
			.orElseThrow(() -> new BusinessException(ErrorCode.VERIFICATION_NOT_FOUND));
		if (latest.isVerified()) {
			throw new BusinessException(ErrorCode.VERIFICATION_ALREADY_USED);
		}
		verify(latest, code, LocalDateTime.now());
		return latest;
	}

	/** 비밀번호 재설정 인증을 마친 행에 1회용 토큰을 붙이고 원문을 돌려준다. 원문은 저장하지 않는다 */
	@Transactional
	public String issueResetToken(VerificationCode verified) {
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		String token = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		verified.attachResetToken(hash(token));
		return token;
	}

	/**
	 * 재설정 토큰을 한 번 쓰고, 인증한 이메일을 돌려준다. 없거나, 10분이 지났거나, 이미 쓴 토큰이면
	 * 400 INVALID_PASSWORD_RESET_TOKEN.
	 */
	@Transactional
	public String consumeResetToken(String token) {
		LocalDateTime now = LocalDateTime.now();
		VerificationCode verified = verificationCodeRepository.findForUpdateByResetTokenHash(hash(token))
			.filter(found -> found.isResetTokenUsable(now, RESET_TOKEN_VALID_MINUTES))
			.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_PASSWORD_RESET_TOKEN));
		verified.consume(now);
		// 같은 이메일로 먼저 받아 둔 다른 재설정 토큰도 함께 못 쓰게 한다 (인증을 두 번 했을 때)
		verificationCodeRepository.consumeOtherResetTokens(verified.getTarget(), now);
		return verified.getTarget();
	}

	/** 5회 틀렸으면 429, 5분이 지났으면 400 EXPIRED, 틀리면 400 MISMATCH(틀린 횟수 +1). 맞으면 인증 완료로 바꾼다 */
	private void verify(VerificationCode latest, String code, LocalDateTime now) {
		if (latest.attemptsExceeded()) {
			throw new BusinessException(ErrorCode.VERIFICATION_ATTEMPTS_EXCEEDED);
		}
		if (latest.isExpired(now)) {
			throw new BusinessException(ErrorCode.VERIFICATION_CODE_EXPIRED);
		}
		if (!latest.matches(hash(code))) {
			latest.recordFailure();
			throw new BusinessException(ErrorCode.VERIFICATION_CODE_MISMATCH);
		}
		latest.markVerified(now);
	}

	/**
	 * 가입할 때: 이 이메일·번호가 30분 안에 인증을 마쳤는지. 아니면 400 EMAIL_NOT_VERIFIED / PHONE_NOT_VERIFIED.
	 * 인증을 마친 기록으로 판단해서, 인증 뒤에 누가 다시 발송을 요청해도 가입이 막히지 않는다
	 */
	public void checkVerified(VerificationChannel channel, String target) {
		boolean verified = verificationCodeRepository
			.findFirstByChannelAndTargetAndPurposeAndVerifiedAtIsNotNullOrderByVerificationCodeIdDesc(channel, target,
				VerificationPurpose.SIGNUP)
			.map(latest -> latest.isVerifiedWithin(LocalDateTime.now(), VERIFIED_VALID_MINUTES))
			.orElse(false);
		if (!verified) {
			throw new BusinessException(channel == VerificationChannel.EMAIL
				? ErrorCode.EMAIL_NOT_VERIFIED : ErrorCode.PHONE_NOT_VERIFIED);
		}
	}

	private void checkNotRegistered(VerificationChannel channel, String target) {
		if (channel == VerificationChannel.EMAIL && memberRepository.existsByEmail(target)) {
			throw new BusinessException(ErrorCode.MEMBER_EMAIL_DUPLICATED);
		}
		if (channel == VerificationChannel.PHONE && memberRepository.existsByPhone(target)) {
			throw new BusinessException(ErrorCode.MEMBER_PHONE_DUPLICATED);
		}
	}

	private java.util.Optional<VerificationCode> findLatest(VerificationChannel channel, String target,
		VerificationPurpose purpose) {
		return verificationCodeRepository.findFirstByChannelAndTargetAndPurposeOrderByVerificationCodeIdDesc(channel,
			target, purpose);
	}

	private static String hash(String code) {
		try {
			return HexFormat.of().formatHex(
				MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
