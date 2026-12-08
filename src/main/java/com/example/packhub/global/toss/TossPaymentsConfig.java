package com.example.packhub.global.toss;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(TossPaymentsProperties.class)
public class TossPaymentsConfig {

	private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
	/** 토스 문서: 자동결제 승인은 최대 60초가 걸릴 수 있어 타임아웃을 60초 이상으로 둔다 */
	private static final Duration READ_TIMEOUT = Duration.ofSeconds(65);

	/**
	 * Spring Boot 4는 RestClient.Builder 자동 설정이 별도 모듈(spring-boot-restclient)이라 주입받지 않고 직접 만든다.
	 * (테스트 의존성에는 그 모듈이 들어 있어 테스트에서는 주입이 되지만 실제 실행에서는 빈이 없다)
	 */
	@Bean
	public RestClient tossRestClient(TossPaymentsProperties properties) {
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
		requestFactory.setReadTimeout(READ_TIMEOUT);
		return RestClient.builder()
			.baseUrl(properties.baseUrl())
			.requestFactory(requestFactory)
			.defaultHeader(HttpHeaders.AUTHORIZATION, basicAuth(properties.secretKey()))
			.build();
	}

	/** 토스 인증 헤더: 시크릿 키 뒤에 콜론(:)을 붙여 Base64로 인코딩한다. 콜론을 빠뜨리면 UNAUTHORIZED_KEY */
	static String basicAuth(String secretKey) {
		String value = (secretKey == null ? "" : secretKey) + ":";
		return "Basic " + Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
	}
}
