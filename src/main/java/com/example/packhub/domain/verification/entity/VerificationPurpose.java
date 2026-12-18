package com.example.packhub.domain.verification.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 인증번호를 어디에 쓰는지. 용도마다 따로 찾아서, 가입용 인증으로 비밀번호를 바꾸는 식으로 섞어 쓰지 못한다.
 * 메일 제목·안내 문구도 용도마다 다르다.
 */
@Getter
@RequiredArgsConstructor
public enum VerificationPurpose {

	/** 회원가입(1-3) */
	SIGNUP("[PackHub] 이메일 인증번호", "회원가입 화면"),
	/** 아이디 찾기(2-2), 가입한 휴대폰 번호로 인증 */
	FIND_ID("[PackHub] 아이디 찾기 인증번호", "아이디 찾기 화면"),
	/** 비밀번호 재설정(2-2), 가입한 이메일로 인증 */
	RESET_PASSWORD("[PackHub] 비밀번호 재설정 인증번호", "비밀번호 재설정 화면");

	private final String mailSubject;
	private final String screenName;
}
