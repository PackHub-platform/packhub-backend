package com.example.packhub.domain.verification.repository;

import com.example.packhub.domain.verification.entity.VerificationChannel;
import com.example.packhub.domain.verification.entity.VerificationCode;
import com.example.packhub.domain.verification.entity.VerificationPurpose;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VerificationCodeRepository extends JpaRepository<VerificationCode, Long> {

	/** 이 수단·대상·용도로 가장 최근에 보낸 인증번호 */
	Optional<VerificationCode> findFirstByChannelAndTargetAndPurposeOrderByVerificationCodeIdDesc(
		VerificationChannel channel, String target, VerificationPurpose purpose);

	/**
	 * 확인 요청용. 같은 대상의 확인 요청이 동시에 와도 틀린 횟수가 빠짐없이 쌓이도록 행을 잠그고 조회한다
	 * (잠그지 않으면 두 요청이 같은 횟수를 읽고 둘 다 +1만 저장해서 5회 제한을 넘겨 시도할 수 있다)
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
		SELECT v FROM VerificationCode v
		WHERE v.channel = :channel AND v.target = :target AND v.purpose = :purpose
		ORDER BY v.verificationCodeId DESC
		LIMIT 1
		""")
	Optional<VerificationCode> findLatestForUpdate(@Param("channel") VerificationChannel channel,
		@Param("target") String target, @Param("purpose") VerificationPurpose purpose);

	/** 가입 검사용. 인증을 마친 가장 최근 기록 (인증 뒤에 다시 발송해도 이 기록으로 판단한다) */
	Optional<VerificationCode> findFirstByChannelAndTargetAndPurposeAndVerifiedAtIsNotNullOrderByVerificationCodeIdDesc(
		VerificationChannel channel, String target, VerificationPurpose purpose);

	/** 비밀번호 재설정: 토큰 해시로 찾는다. 같은 토큰으로 동시에 두 번 바꾸지 못하게 행을 잠근다 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<VerificationCode> findForUpdateByResetTokenHash(String resetTokenHash);

	/** 비밀번호를 바꿨을 때 이 이메일의 아직 쓰지 않은 재설정 토큰을 모두 쓴 것으로 바꾼다 */
	@Modifying
	@Query("""
		UPDATE VerificationCode v SET v.consumedAt = :now
		WHERE v.channel = com.example.packhub.domain.verification.entity.VerificationChannel.EMAIL
		  AND v.target = :email
		  AND v.purpose = com.example.packhub.domain.verification.entity.VerificationPurpose.RESET_PASSWORD
		  AND v.resetTokenHash IS NOT NULL AND v.consumedAt IS NULL
		""")
	int consumeOtherResetTokens(@Param("email") String email, @Param("now") LocalDateTime now);
}
