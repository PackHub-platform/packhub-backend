package com.example.packhub.domain.verification.service;

import com.example.packhub.domain.verification.entity.VerificationChannel;
import com.example.packhub.domain.verification.entity.VerificationPurpose;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * 인증번호를 실제로 보내는 곳.
 * 이메일: 발송용 Gmail 계정(spring.mail.username)이 설정돼 있으면 메일로 보낸다 (2026-11-30, 기능명세서 1-3).
 * 계정이 없는 환경(로컬·테스트)과 휴대폰은 서버 로그로 출력한다. 휴대폰은 기능명세서상 외부 본인인증 서비스라 기말에 붙인다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VerificationCodeSender {

	private final ObjectProvider<JavaMailSender> mailSender;

	@Value("${spring.mail.username:}")
	private String mailUsername;

	/** 메일 발송에 실패하면 503 EMAIL_SEND_FAILED. 호출한 쪽 트랜잭션이 되돌려져서 인증번호 기록도 남지 않는다 */
	public void send(VerificationChannel channel, String target, String code, VerificationPurpose purpose) {
		if (channel == VerificationChannel.EMAIL && !mailUsername.isBlank()) {
			sendMail(target, code, purpose);
			return;
		}
		log.info("[인증번호] {} {} {} → {}", purpose, channel, target, code);
	}

	private void sendMail(String to, String code, VerificationPurpose purpose) {
		SimpleMailMessage message = new SimpleMailMessage();
		message.setFrom("PackHub <" + mailUsername + ">");
		message.setTo(to);
		message.setSubject(purpose.getMailSubject());
		message.setText("""
			안녕하세요, PackHub입니다.

			이메일 인증번호는 [%s] 입니다.
			5분 안에 %s에 입력해 주세요.

			본인이 요청하지 않았다면 이 메일은 무시하셔도 됩니다.
			""".formatted(code, purpose.getScreenName()));
		try {
			mailSender.getObject().send(message);
			log.info("[인증번호] EMAIL {} 메일 발송 완료", to);
		} catch (MailException e) {
			log.warn("[인증번호] EMAIL {} 메일 발송 실패: {}", to, e.getMessage());
			throw new BusinessException(ErrorCode.EMAIL_SEND_FAILED);
		}
	}
}
