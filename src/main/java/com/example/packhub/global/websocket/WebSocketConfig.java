package com.example.packhub.global.websocket;

import com.example.packhub.global.security.CorsProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

/**
 * 웹소켓(STOMP) 설정. 서버가 회원에게 먼저 알릴 때만 쓰고, 회원이 보내는 요청은 모두 REST API로 받는다.
 * 브로커(누가 연결돼 있는지)는 이 서버의 메모리에 있다. 서버를 두 대 이상으로 늘리면 외부 브로커로 바꿔야 한다.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

	/** 연결 주소. /api 아래라 CORS 허용 주소도 REST와 같이 적용된다 */
	public static final String ENDPOINT = "/api/v1/ws";

	/** 연결이 살아 있는지 양쪽이 10초마다 확인한다. 중간 프록시가 조용한 연결을 끊는 것도 막는다 */
	private static final long[] HEARTBEAT_MILLIS = {10_000, 10_000};

	private final CorsProperties corsProperties;
	private final StompAuthInterceptor stompAuthInterceptor;
	private final StompErrorHandler stompErrorHandler;
	private final WebSocketSessionExpirer sessionExpirer;
	private final TaskScheduler brokerScheduler;

	public WebSocketConfig(CorsProperties corsProperties, StompAuthInterceptor stompAuthInterceptor,
		StompErrorHandler stompErrorHandler, WebSocketSessionExpirer sessionExpirer,
		@Lazy @Qualifier("messageBrokerTaskScheduler") TaskScheduler brokerScheduler) {
		this.corsProperties = corsProperties;
		this.stompAuthInterceptor = stompAuthInterceptor;
		this.stompErrorHandler = stompErrorHandler;
		this.sessionExpirer = sessionExpirer;
		this.brokerScheduler = brokerScheduler;
	}

	@Override
	public void registerStompEndpoints(StompEndpointRegistry registry) {
		registry.addEndpoint(ENDPOINT)
			.setAllowedOrigins(corsProperties.allowedOrigins().toArray(String[]::new));
		registry.setErrorHandler(stompErrorHandler);
	}

	@Override
	public void configureMessageBroker(MessageBrokerRegistry registry) {
		registry.enableSimpleBroker("/queue")
			.setHeartbeatValue(HEARTBEAT_MILLIS)
			.setTaskScheduler(brokerScheduler);
		registry.setUserDestinationPrefix("/user");
		// 보낸 순서대로 나가게 한다. 끄면 여러 스레드가 나눠 보내 순서가 바뀔 수 있다
		registry.setPreservePublishOrder(true);
	}

	@Override
	public void configureClientInboundChannel(ChannelRegistration registration) {
		registration.interceptors(stompAuthInterceptor);
	}

	@Override
	public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
		registration.addDecoratorFactory(sessionExpirer);
	}
}
