package com.example.packhub.domain.admin.repository;

import com.example.packhub.domain.member.entity.MemberStatus;
import com.example.packhub.domain.member.entity.MemberType;

/** 관리자 회원 목록 조회 결과 한 줄 (회원 + 삭제되지 않은 업체의 이름) */
public record AdminMemberRow(Long memberId, MemberType memberType, String name, String companyName,
	MemberStatus status) {
}
