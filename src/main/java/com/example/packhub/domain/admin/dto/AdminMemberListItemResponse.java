package com.example.packhub.domain.admin.dto;

import com.example.packhub.domain.member.entity.MemberStatus;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.subscription.entity.BillingCycle;
import com.example.packhub.domain.subscription.entity.GrantType;

/**
 * 관리자 회원 목록의 한 줄 (15-1).
 *
 * @param name         회원 이름. 탈퇴한 회원은 "탈퇴한 회원"
 * @param companyName  업체명. 업체를 등록하지 않았거나 삭제됐으면 null (일반회원도 null)
 * @param subscription 이용 중인 이용권. 없으면 null (기업회원은 "미보유", 일반회원은 "무료"로 표시)
 */
public record AdminMemberListItemResponse(
	Long memberId,
	MemberType memberType,
	String name,
	String companyName,
	MemberStatus status,
	SubscriptionLabel subscription
) {

	/**
	 * 목록의 이용권 칸 ("29,000원 · 유료", "79,000원 · 관리자 무료").
	 *
	 * @param monthlyPrice 플랜의 월 가격. 연간 결제여도 플랜을 구분하는 표시라 월 가격을 준다. 상담형(파트너)은 null
	 * @param grantType    PAID(유료), ADMIN_FREE(관리자 무료)
	 */
	public record SubscriptionLabel(String planName, Long monthlyPrice, BillingCycle billingCycle,
		GrantType grantType) {
	}
}
