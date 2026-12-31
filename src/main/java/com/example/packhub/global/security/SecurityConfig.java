package com.example.packhub.global.security;

import com.example.packhub.global.security.jwt.JwtAuthenticationFilter;
import com.example.packhub.global.security.jwt.JwtProperties;
import com.example.packhub.global.security.jwt.JwtProvider;
import com.example.packhub.global.websocket.WebSocketConfig;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
@EnableConfigurationProperties({JwtProperties.class, CorsProperties.class})
public class SecurityConfig {

	/** 로그인 없이 모든 메서드로 열어 두는 경로 */
	private static final String[] PUBLIC_PATHS = {
		"/api/v1/auth/**",
		"/swagger-ui/**",
		"/swagger-ui.html",
		"/v3/api-docs/**",
		"/error"
	};

	/** 로그인 없이 조회(GET)만 열어 두는 경로. 다른 도메인도 조회 공개가 필요하면 여기에 추가한다 */
	private static final String[] PUBLIC_GET_PATHS = {
		"/api/v1/terms/**",
		"/api/v1/requests/**",
		"/api/v1/outsourcings/**",
		"/api/v1/companies/**",
		"/api/v1/categories/**",
		"/api/v1/certification-types/**",
		"/api/v1/regions/**",
		"/api/v1/production-conditions/**",
		"/api/v1/trade-conditions/**",
		"/api/v1/trades/**",
		"/api/v1/job-conditions/**",
		"/api/v1/jobs/**",
		"/api/v1/notices/**",
		"/actuator/health" // 배포 스크립트가 앱이 떴는지 확인한다. {"status":"UP"}만 내려준다
	};

	private final JwtAuthenticationEntryPoint authenticationEntryPoint;
	private final JwtAccessDeniedHandler accessDeniedHandler;
	private final JwtProvider jwtProvider;

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http
			// 다른 도메인(프론트)에서 오는 요청을 허용한다. 브라우저의 사전 확인 요청(OPTIONS)이 토큰 검사에 막히지 않도록 Security에서 처리한다
			.cors(Customizer.withDefaults())
			// JWT를 헤더로 보내는 API 서버라 쿠키 기반 공격(CSRF) 방어와 폼 로그인·세션이 필요 없다
			.csrf(AbstractHttpConfigurer::disable)
			.formLogin(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> auth
				// /api/v1/auth/** 중 로그아웃만 로그인이 필요하다. 위에서부터 먼저 맞는 규칙이 적용되므로 공개 경로보다 앞에 둔다
				.requestMatchers("/api/v1/auth/logout").authenticated()
				.requestMatchers(PUBLIC_PATHS).permitAll()
				// 업체 조회(GET)는 공개지만 내 업체 조회는 로그인이 필요하다
				.requestMatchers("/api/v1/companies/me").authenticated()
				// 웹소켓 연결 요청에는 토큰을 못 붙인다. 연결된 뒤 STOMP CONNECT에서 확인한다 (StompAuthInterceptor)
				.requestMatchers(HttpMethod.GET, WebSocketConfig.ENDPOINT).permitAll()
				.requestMatchers(HttpMethod.GET, PUBLIC_GET_PATHS).permitAll()
				.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
				.anyRequest().authenticated())
			// 아이디·비밀번호 폼 로그인 필터 자리 앞에서 토큰을 먼저 확인한다
			.addFilterBefore(new JwtAuthenticationFilter(jwtProvider), UsernamePasswordAuthenticationFilter.class)
			.exceptionHandling(exception -> exception
				.authenticationEntryPoint(authenticationEntryPoint)
				.accessDeniedHandler(accessDeniedHandler));
		return http.build();
	}

	/** CORS 규칙. 허용 주소는 프로필별 yml의 packhub.cors.allowed-origins에서 읽는다 */
	@Bean
	public CorsConfigurationSource corsConfigurationSource(CorsProperties corsProperties) {
		CorsConfiguration config = new CorsConfiguration();
		config.setAllowedOrigins(corsProperties.allowedOrigins());
		config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
		// TossPayments-Test-Code: 결제 승인에서 토스 에러를 재현할 때 프론트가 보낸다 (local·dev에서만 쓰임, SubscriptionService)
		config.setAllowedHeaders(List.of("Authorization", "Content-Type", "TossPayments-Test-Code"));
		config.setMaxAge(3600L); // 브라우저가 사전 확인 결과를 1시간 기억한다
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/**", config);
		return source;
	}

	/** 비밀번호 해시. 기본은 BCrypt이고, 저장값 앞에 알고리즘 이름이 붙어 나중에 바꾸기 쉽다 */
	@Bean
	public PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}
}
