package com.example.packhub.domain.filter.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 구인구직 추가조건 목록 (필터 통합 문서 "구인·구직 추가조건 필터"의 3필터, 여러 개 선택).
 * 업체·의뢰·외주(ProductionCondition), 중고거래(TradeCondition)와 목록이 달라서 따로 둔다.
 * 문서 순서 그대로이고, 화면에서도 이 순서로 보여 준다.
 * DB에는 코드(상수 이름)를 저장하므로, 이미 쓰인 상수 이름은 바꾸지 않는다. 표시명은 자유롭게 고쳐도 된다.
 */
@Getter
@RequiredArgsConstructor
public enum JobCondition {

	// 고용형태
	FULL_TIME("정규직"),
	CONTRACT("계약직"),
	DAILY("단기·일용직"),
	PART_TIME("시간제·아르바이트"),
	// 근무형태
	DAY_SHIFT("주간고정"),
	NIGHT_SHIFT("야간고정"),
	TWO_SHIFT("2교대"),
	THREE_SHIFT("3교대"),
	FIVE_DAYS("주 5일 근무"),
	SIX_DAYS("주 6일 근무"),
	// 직급·역할
	CHIEF_OPERATOR("기장"),
	ASSISTANT_OPERATOR("부기장"),
	HELPER("조수·보조"),
	// 근무조건·복지
	ALTERNATE_SATURDAY("격주 토요일 근무"),
	HOURS_NEGOTIABLE("근무시간 협의"),
	DAYS_NEGOTIABLE("근무요일 협의"),
	TRAINING("기술교육 지원"),
	DORMITORY("기숙사 제공"),
	SHUTTLE_BUS("통근버스 운행"),
	MEALS("식사 제공"),
	TRANSPORT_ALLOWANCE("교통비·유류비 지원"),
	BONUS("상여금 지급"),
	INCENTIVE("성과급 지급"),
	SALARY_NEGOTIABLE("급여협의 가능"),
	URGENT("급구"),
	IMMEDIATE_START("즉시근무 가능");

	private final String label;
}
