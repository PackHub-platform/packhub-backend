package com.example.packhub.domain.subscription.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class BillingKeyEncryptorTest {

	private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);
	private static final String BILLING_KEY = "Z_t5vOvQxrj4499PeiJcjen28-V2RyqgYTwN44Rdzk0=";

	private final BillingKeyEncryptor encryptor = new BillingKeyEncryptor(KEY);

	@Test
	void 암호화한_값을_복호화하면_원래_빌링키가_나온다() {
		String encrypted = encryptor.encrypt(BILLING_KEY);

		assertThat(encrypted).isNotEqualTo(BILLING_KEY);
		assertThat(encryptor.decrypt(encrypted)).isEqualTo(BILLING_KEY);
	}

	@Test
	void 같은_빌링키도_암호화할_때마다_결과가_다르다() {
		assertThat(encryptor.encrypt(BILLING_KEY)).isNotEqualTo(encryptor.encrypt(BILLING_KEY));
	}

	@Test
	void 최대_길이_200자_빌링키를_암호화해도_컬럼_길이_500자_안에_들어간다() {
		assertThat(encryptor.encrypt("a".repeat(200))).hasSizeLessThanOrEqualTo(500);
	}

	@Test
	void 다른_키로는_복호화할_수_없다() {
		String encrypted = encryptor.encrypt(BILLING_KEY);
		byte[] otherKey = new byte[32];
		otherKey[0] = 1;
		BillingKeyEncryptor other = new BillingKeyEncryptor(Base64.getEncoder().encodeToString(otherKey));

		assertThatThrownBy(() -> other.decrypt(encrypted)).isInstanceOf(IllegalStateException.class);
	}

	@Test
	void 키가_32바이트가_아니면_시작할_때_실패한다() {
		assertThatThrownBy(() -> new BillingKeyEncryptor(Base64.getEncoder().encodeToString(new byte[16])))
			.isInstanceOf(IllegalStateException.class);
	}
}
