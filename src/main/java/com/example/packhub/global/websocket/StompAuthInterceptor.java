package com.example.packhub.global.websocket;

import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import com.example.packhub.global.security.LoginMember;
import com.example.packhub.global.security.jwt.JwtProvider;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

/**
 * 회원이 웹소켓으로 보낸 STOMP 명령을 확인한다.
 * 브라우저의 웹소켓은 HTTP 헤더를 못 붙여서, 연결된 뒤 첫 명령(CONNECT)의 Authorization 헤더로 토큰을 받는다.
 * 여기서 예외를 던지면 StompErrorHandler가 ERROR를 보내고 연결을 끊는다.
 */
@Component
@RequiredArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {

	/** 구독할 수 있는 주소. 앞의 /user는 "나"라는 뜻이라 다른 회원의 것은 받을 수 없다 */
	public static final String CHAT_SUBSCRIPTION = "/user" + StompDestinations.CHAT_QUEUE;

	private static final String BEARER_PREFIX = "Bearer ";

	private final JwtProvider jwtProvider;
	private final WebSocketSessionExpirer sessionExpirer;

	@Override
	public Message<?> preSend(Message<?> message, MessageChannel channel) {
		StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
		if (accessor == null || accessor.getCommand() == null) {
			return message; // 연결 확인용 heartbeat
		}
		StompCommand command = accessor.getCommand();
		if (command == StompCommand.CONNECT || command == StompCommand.STOMP) {
			connect(accessor);
		} else if (command == StompCommand.SUBSCRIBE) {
			if (accessor.getUser() == null) {
				throw new BusinessException(ErrorCode.UNAUTHORIZED);
			}
			if (!CHAT_SUBSCRIPTION.equals(accessor.getDestination())) {
				throw new BusinessException(ErrorCode.FORBIDDEN);
			}
		} else if (command == StompCommand.SEND) {
			// 보내기는 REST API만 쓴다. 열어 두면 /queue로 직접 보내 다른 회원에게 가짜 메시지를 줄 수 있다
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		return message;
	}

	private void connect(StompHeaderAccessor accessor) {
		String header = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
		if (header == null || !header.startsWith(BEARER_PREFIX)) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED);
		}
		String token = header.substring(BEARER_PREFIX.length());
		try {
			LoginMember loginMember = jwtProvider.parse(token);
			accessor.setUser(new StompPrincipal(loginMember.memberId()));
			sessionExpirer.closeAt(accessor.getSessionId(), jwtProvider.getExpiration(token));
		} catch (ExpiredJwtException e) {
			throw new BusinessException(ErrorCode.TOKEN_EXPIRED);
		} catch (JwtException | IllegalArgumentException e) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED);
		}
	}
}
