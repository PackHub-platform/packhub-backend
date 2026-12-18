package com.example.packhub.global.toss;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param secretKey 토스페이먼츠 "API 개별 연동" 시크릿 키 (test_sk_* / live_sk_*). 서버에서만 쓰고 응답·로그에 남기지 않는다
 * @param baseUrl   토스페이먼츠 API 주소. 테스트·라이브 모두 같고 키로 구분한다
 */
@ConfigurationProperties("packhub.toss")
public record TossPaymentsProperties(
	String secretKey,
	String baseUrl
) {
}
