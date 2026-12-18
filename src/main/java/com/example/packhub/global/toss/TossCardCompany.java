package com.example.packhub.global.toss;

import java.util.Arrays;

/**
 * 토스페이먼츠 국내 카드사 코드 → 화면에 보여 줄 이름.
 * 응답의 card.issuerCode(발급사 두 자리 코드)를 이름으로 바꿀 때 쓴다.
 * 출처: https://docs.tosspayments.com/codes/org-codes#카드사-코드
 */
public enum TossCardCompany {

	IBK_BC("3K", "기업BC카드"),
	GWANGJUBANK("46", "광주은행"),
	LOTTE("71", "롯데카드"),
	KDBBANK("30", "산업은행"),
	BC("31", "BC카드"),
	SAMSUNG("51", "삼성카드"),
	SAEMAUL("38", "새마을금고"),
	SHINHAN("41", "신한카드"),
	SHINHYEOP("62", "신협"),
	CITI("36", "씨티카드"),
	WOORI_BC("33", "우리카드"),
	WOORI("W1", "우리카드"),
	POST("37", "우체국"),
	SAVINGBANK("39", "저축은행"),
	JEONBUKBANK("35", "전북은행"),
	JEJUBANK("42", "제주은행"),
	KAKAOBANK("15", "카카오뱅크"),
	KBANK("3A", "케이뱅크"),
	TOSSBANK("24", "토스뱅크"),
	HANA("21", "하나카드"),
	HYUNDAI("61", "현대카드"),
	KOOKMIN("11", "KB국민카드"),
	NONGHYEOP("91", "NH농협카드"),
	SUHYEOP("34", "Sh수협은행");

	/** 목록에 없는 코드(새로 생긴 카드사 등)일 때 보여 줄 이름 */
	private static final String UNKNOWN_NAME = "카드";

	private final String code;
	private final String displayName;

	TossCardCompany(String code, String displayName) {
		this.code = code;
		this.displayName = displayName;
	}

	public static String nameOf(String issuerCode) {
		return Arrays.stream(values())
			.filter(company -> company.code.equals(issuerCode))
			.findFirst()
			.map(company -> company.displayName)
			.orElse(UNKNOWN_NAME);
	}
}
