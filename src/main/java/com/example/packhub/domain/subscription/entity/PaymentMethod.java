package com.example.packhub.domain.subscription.entity;

import com.example.packhub.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 자동결제에 쓰는 등록 카드. 카드번호 원문은 저장하지 않고, 토스가 준 빌링키를 암호화해 저장한다.
 * 카드 표시용 값(cardBrand, cardLast4)은 토스가 준 가려진 정보를 그대로 쓴다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentMethod extends BaseTimeEntity {

	/** 카드번호 끝자리 길이 (cardLast4) */
	private static final int LAST_DIGITS = 4;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long paymentMethodId;

	@Column(nullable = false)
	private Long memberId;

	/** BillingKeyEncryptor로 암호화한 빌링키 */
	@Column(nullable = false, length = 500)
	private String pgBillingKey;

	/** 카드사 이름 (예: 현대카드) */
	@Column(length = 20)
	private String cardBrand;

	@Enumerated(EnumType.STRING)
	@Column(length = 30)
	private CardKind cardKind;

	/** 토스가 준 카드번호의 끝 4자리. 토스가 일부를 가려서 주므로 '123*'처럼 *가 들어갈 수 있다 */
	@Column(length = 4, columnDefinition = "char(4)")
	private String cardLast4;

	/** 만료 연월. 토스 빌링 응답에 없어 비워 둔다 */
	@Column(length = 6, columnDefinition = "char(6)")
	private String expiresYm;

	@Column(nullable = false)
	private boolean isPrimary;

	private LocalDateTime deletedAt;

	public static PaymentMethod registerCard(Long memberId, String encryptedBillingKey, String cardBrand,
		CardKind cardKind, String maskedCardNumber) {
		PaymentMethod method = new PaymentMethod();
		method.memberId = memberId;
		method.pgBillingKey = encryptedBillingKey;
		method.cardBrand = cardBrand;
		method.cardKind = cardKind;
		method.cardLast4 = lastDigits(maskedCardNumber);
		method.isPrimary = true;
		return method;
	}

	/** 쓰지 않는 카드 (결제 실패, 다른 카드로 변경). 토스의 빌링키도 함께 지운다 (SubscriptionService) */
	public void delete() {
		this.isPrimary = false;
		this.deletedAt = LocalDateTime.now();
	}

	public boolean isDeleted() {
		return deletedAt != null;
	}

	/** 결제 내역에 남길 결제수단 요약 (예: 현대카드 · 123*) */
	public String summary() {
		return cardLast4 == null ? cardBrand : cardBrand + " · " + cardLast4;
	}

	private static String lastDigits(String maskedCardNumber) {
		if (maskedCardNumber == null || maskedCardNumber.length() < LAST_DIGITS) {
			return null;
		}
		return maskedCardNumber.substring(maskedCardNumber.length() - LAST_DIGITS);
	}
}
