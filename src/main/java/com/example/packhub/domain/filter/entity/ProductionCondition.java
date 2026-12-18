package com.example.packhub.domain.filter.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 제작·거래 조건 목록 (필터 통합 문서의 필터 3). 업체·의뢰·외주가 같은 목록을 쓴다.
 * 중고거래(상품상태·거래조건)·구인구직(추가조건)은 목록이 달라서 따로 만든다.
 * 문서 순서 그대로이고, 화면에서도 이 순서로 보여 준다.
 * DB에는 코드(상수 이름)를 저장하므로, 이미 쓰인 상수 이름은 바꾸지 않는다. 표시명은 자유롭게 고쳐도 된다.
 */
@Getter
@RequiredArgsConstructor
public enum ProductionCondition {

	SMALL_BATCH("소량제작 가능"),
	MASS_PRODUCTION("대량생산 가능"),
	STOCK_SMALL_PURCHASE("기성품 소량구매 가능"),
	DIRECT_MANUFACTURING("직접 제조"),
	DESIGN_SUPPORT("디자인 지원"),
	SAMPLE_AVAILABLE("샘플제작·제공 가능"),
	TURNKEY("자재 조달부터 완제품까지 일괄제작"),
	CUSTOMER_MATERIAL("고객 제공 자재로 가공 가능"),
	PARTIAL_PROCESS("부분공정 가공 가능"),
	RECYCLED_MATERIAL("재생원료 적용 가능"),
	MONO_MATERIAL("단일재질 개발 가능"),
	URGENT_PRODUCTION("긴급제작 협의 가능"),
	QUICK_STOCK_SHIPPING("재고품 빠른 출고 가능"),
	SPLIT_DELIVERY("분할납품 가능"),
	EXPORT("해외납품·수출 가능"),
	EQUIPMENT_INSTALLATION("설비 설치·시운전·A/S 지원");

	private final String label;
}
