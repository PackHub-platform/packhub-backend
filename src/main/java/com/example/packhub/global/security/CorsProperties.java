package com.example.packhub.global.security;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application-{프로필}.yml의 packhub.cors.* 설정.
 *
 * @param allowedOrigins 브라우저에서 API를 호출할 수 있는 프론트 주소 (예: http://localhost:3000). 끝에 /를 붙이지 않는다
 */
@ConfigurationProperties("packhub.cors")
public record CorsProperties(List<String> allowedOrigins) {
}
