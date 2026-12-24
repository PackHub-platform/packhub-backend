package com.example.packhub.domain.admin.dto;

import com.example.packhub.domain.subscription.entity.PlanCode;
import java.util.List;

/**
 * 회원 현황 (15-1 상단). 탈퇴한 회원과 관리자 계정은 빼고, 정지된 회원은 센다.
 *
 * @param generalCount        일반회원 수
 * @param companyCount        기업회원 수
 * @param companyPlans        기업회원의 이용 중 이용권을 플랜별로 센 인원 (유료·관리자 무료 합계)
 * @param noSubscriptionCount 이용 중 이용권이 없는 기업회원 수
 */
public record AdminMemberSummaryResponse(
	long generalCount,
	long companyCount,
	List<PlanCount> companyPlans,
	long noSubscriptionCount
) {

	/**
	 * @param monthlyPrice 월 가격(원). 화면의 "29,000원 24명" 표시에 쓴다. 상담형(파트너)은 null
	 */
	public record PlanCount(Long planId, PlanCode code, String name, Long monthlyPrice, long memberCount) {
	}
}
