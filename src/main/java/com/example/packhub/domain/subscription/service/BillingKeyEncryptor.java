package com.example.packhub.domain.subscription.service;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 빌링키를 AES-256-GCM으로 암호화·복호화한다. 저장 형식은 Base64(IV 12바이트 + 암호문 + 인증 태그).
 * 키는 환경 변수 BILLING_KEY_SECRET(32바이트를 Base64로 인코딩한 값)로 받는다.
 * TODO(운영): 키를 AWS KMS(또는 Secrets Manager)로 옮길 수 있다. 옮길 때는 이 클래스만 바꾸면 된다.
 *  키를 바꾸면 이미 저장된 빌링키를 새 키로 다시 암호화해야 한다.
 */
@Component
public class BillingKeyEncryptor {

	private static final String TRANSFORMATION = "AES/GCM/NoPadding";
	private static final int KEY_BYTES = 32;
	private static final int IV_BYTES = 12;
	private static final int TAG_BITS = 128;

	private final SecretKey key;
	private final SecureRandom random = new SecureRandom();

	public BillingKeyEncryptor(@Value("${packhub.billing-key.secret}") String base64Key) {
		byte[] keyBytes = Base64.getDecoder().decode(base64Key);
		if (keyBytes.length != KEY_BYTES) {
			throw new IllegalStateException("BILLING_KEY_SECRET은 32바이트 키를 Base64로 인코딩한 값이어야 합니다.");
		}
		this.key = new SecretKeySpec(keyBytes, "AES");
	}

	public String encrypt(String plainText) {
		try {
			byte[] iv = new byte[IV_BYTES];
			random.nextBytes(iv);
			Cipher cipher = Cipher.getInstance(TRANSFORMATION);
			cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
			byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
			return Base64.getEncoder().encodeToString(
				ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array());
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("빌링키 암호화에 실패했습니다.", e);
		}
	}

	public String decrypt(String cipherText) {
		try {
			byte[] decoded = Base64.getDecoder().decode(cipherText);
			Cipher cipher = Cipher.getInstance(TRANSFORMATION);
			cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, decoded, 0, IV_BYTES));
			byte[] plain = cipher.doFinal(decoded, IV_BYTES, decoded.length - IV_BYTES);
			return new String(plain, StandardCharsets.UTF_8);
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("빌링키 복호화에 실패했습니다.", e);
		}
	}
}
