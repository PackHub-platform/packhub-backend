package com.example.packhub.domain.member.dto;

import java.time.LocalDateTime;

/**
 * 비밀번호 재설정 인증 성공. 새 비밀번호 요청에 resetToken을 같이 보낸다.
 *
 * @param email      비밀번호를 바꿀 계정 (피그마 P02 "변경할 계정")
 * @param resetToken 1회용 재설정 토큰. 이 시각(expiresAt)까지, 한 번만 쓸 수 있다. 저장해 두지 않는다
 * @param expiresAt  이 시각까지 새 비밀번호를 보내야 한다 (인증 뒤 10분)
 */
public record PasswordResetTokenResponse(String email, String resetToken, LocalDateTime expiresAt) {
}
