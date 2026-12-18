package com.example.packhub.domain.verification.entity;

import com.example.packhub.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 이메일·휴대폰 인증번호 1건. 발송할 때마다 새 행이 생기고, 같은 수단·대상·용도의 가장 최근 행으로 판단한다.
 * 비밀번호 재설정은 인증을 마치면 이 행에 1회용 재설정 토큰(해시)을 붙인다.
 * 인증번호 원문은 저장하지 않고 SHA-256 해시만 저장한다 (Refresh Token과 같은 방식).
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VerificationCode extends BaseTimeEntity {

	/** 이만큼 틀리면 다시 발송해야 한다 */
	public static final int MAX_ATTEMPTS = 5;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long verificationCodeId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private VerificationChannel channel;

	/** 이메일 또는 휴대폰 번호 */
	@Column(nullable = false, length = 255)
	private String target;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private VerificationPurpose purpose;

	@Column(nullable = false, length = 255)
	private String codeHash;

	@Column(nullable = false)
	private LocalDateTime expiresAt;

	@Column(nullable = false)
	private int attemptCount;

	private LocalDateTime verifiedAt;

	/** 비밀번호 재설정 토큰의 SHA-256 해시. 재설정 인증을 마쳤을 때만 있다 */
	@Column(length = 255)
	private String resetTokenHash;

	/** 재설정 토큰을 쓴 시각. 한 번 쓰면 다시 못 쓴다 */
	private LocalDateTime consumedAt;

	/** 가입용 인증번호 */
	public static VerificationCode issue(VerificationChannel channel, String target, String codeHash,
		LocalDateTime expiresAt) {
		return issue(channel, target, VerificationPurpose.SIGNUP, codeHash, expiresAt);
	}

	public static VerificationCode issue(VerificationChannel channel, String target, VerificationPurpose purpose,
		String codeHash, LocalDateTime expiresAt) {
		VerificationCode code = new VerificationCode();
		code.channel = channel;
		code.target = target;
		code.purpose = purpose;
		code.codeHash = codeHash;
		code.expiresAt = expiresAt;
		code.attemptCount = 0;
		return code;
	}

	public boolean isVerified() {
		return verifiedAt != null;
	}

	public boolean isExpired(LocalDateTime now) {
		return !now.isBefore(expiresAt);
	}

	public boolean attemptsExceeded() {
		return attemptCount >= MAX_ATTEMPTS;
	}

	public boolean matches(String codeHash) {
		return this.codeHash.equals(codeHash);
	}

	public void recordFailure() {
		this.attemptCount++;
	}

	public void markVerified(LocalDateTime now) {
		this.verifiedAt = now;
	}

	/** 인증을 마친 뒤 validMinutes분이 지나지 않았는지 (가입은 그 안에 마쳐야 한다) */
	public boolean isVerifiedWithin(LocalDateTime now, long validMinutes) {
		return verifiedAt != null && now.isBefore(verifiedAt.plusMinutes(validMinutes));
	}

	/** 재설정 인증을 마쳤을 때 1회용 토큰(해시)을 붙인다 */
	public void attachResetToken(String resetTokenHash) {
		this.resetTokenHash = resetTokenHash;
	}

	/** 재설정 토큰을 쓸 수 있는지: 인증 뒤 validMinutes분 안이고 아직 쓰지 않았다 */
	public boolean isResetTokenUsable(LocalDateTime now, long validMinutes) {
		return purpose == VerificationPurpose.RESET_PASSWORD && consumedAt == null
			&& isVerifiedWithin(now, validMinutes);
	}

	public void consume(LocalDateTime now) {
		this.consumedAt = now;
	}
}
