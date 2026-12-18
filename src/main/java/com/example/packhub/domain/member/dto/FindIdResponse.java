package com.example.packhub.domain.member.dto;

import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberType;
import java.time.LocalDateTime;

/**
 * 아이디 찾기 결과 (피그마 A05 결과, A06 가입 계정 없음). 아이디는 로그인에 쓰는 이메일이다.
 *
 * @param found      이 번호로 가입한 계정이 있으면 true. false면 나머지 칸은 null이다
 * @param email      로그인 아이디(이메일)
 * @param memberType 기업회원(COMPANY)·일반회원(GENERAL)
 * @param joinedAt   가입일
 */
public record FindIdResponse(boolean found, String email, MemberType memberType, LocalDateTime joinedAt) {

	public static FindIdResponse of(Member member) {
		return new FindIdResponse(true, member.getEmail(), member.getMemberType(), member.getCreatedAt());
	}

	public static FindIdResponse notFound() {
		return new FindIdResponse(false, null, null, null);
	}
}
