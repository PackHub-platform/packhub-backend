package com.example.packhub.domain.subscription.entity;

/** 카드 종류. 토스의 cardType(신용·체크·기프트) 중 신용·체크만 저장하고, 그 밖의 값은 비워 둔다 */
public enum CardKind {
	CREDIT,
	CHECK;

	public static CardKind fromToss(String cardType) {
		if ("신용".equals(cardType)) {
			return CREDIT;
		}
		if ("체크".equals(cardType)) {
			return CHECK;
		}
		return null;
	}
}
