package com.example.packhub.domain.filter.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 중고거래 상품상태·거래조건 목록 (필터 통합 문서 "중고거래 필터 최종"의 3필터, 여러 개 선택).
 * 업체·의뢰·외주의 필터 3(ProductionCondition)과 목록이 달라서 따로 둔다.
 * 문서 순서 그대로이고, 화면에서도 이 순서로 보여 준다.
 * DB에는 코드(상수 이름)를 저장하므로, 이미 쓰인 상수 이름은 바꾸지 않는다. 표시명은 자유롭게 고쳐도 된다.
 */
@Getter
@RequiredArgsConstructor
public enum TradeCondition {

	// 상품상태
	NEW_UNUSED("신품·미사용품"),
	USED("중고·사용품"),
	DISPLAY_TESTED("전시·시운전품"),
	REFURBISHED("리퍼·재정비품"),
	OPENED_LEFTOVER("개봉·잔량품"),
	LONG_STORED("장기보관품"),
	STOCK_CLEARANCE("재고정리"),
	FACTORY_CLOSING("공장정리"),
	WORKING("정상작동"),
	PARTIALLY_FAULTY("일부 기능불량"),
	NEEDS_REPAIR("수리필요"),
	NOT_WORKING("작동불가"),
	UNTESTED("작동 미확인"),
	FOR_PARTS("부품용"),
	DISMANTLED("해체품"),
	// 거래조건
	URGENT_SALE("급매"),
	URGENT_BUY("급구"),
	PRICE_NEGOTIABLE("가격협의 가능"),
	BULK_DEAL("일괄거래"),
	SPLIT_DEAL("분할거래 가능"),
	FREE_GIVEAWAY("무료나눔·무상양도"),
	ONSITE_CHECK("현장확인 가능"),
	DEMO_AVAILABLE("작동시연 가능"),
	PICKUP("방문수령"),
	PARCEL_DELIVERY("택배배송 가능"),
	FREIGHT_DELIVERY("화물배송 가능"),
	LOADING_SUPPORT("상차지원 가능"),
	DISMANTLING_SUPPORT("해체지원 가능"),
	INSTALLATION_NEGOTIABLE("설치·시운전 협의");

	private final String label;
}
