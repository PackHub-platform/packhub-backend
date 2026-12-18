package com.example.packhub.domain.member.dto;

/** 비밀번호 변경 완료 (피그마 P05). 이 계정으로 로그인된 모든 기기는 로그아웃된다 */
public record PasswordResetResponse(String email) {
}
