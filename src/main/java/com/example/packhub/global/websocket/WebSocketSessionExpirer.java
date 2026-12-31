package com.example.packhub.global.websocket;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;
import org.springframework.web.socket.handler.WebSocketHandlerDecoratorFactory;

/**
 * Access Token이 만료되는 시각에 웹소켓 연결을 끊는다.
 * 토큰은 연결할 때 한 번만 확인하므로, 끊지 않으면 정지·로그아웃된 회원도 연결을 유지하는 동안 계속 받는다.
 * 프론트는 토큰을 새로 받아 다시 연결한다.
 */
@Slf4j
@Component
public class WebSocketSessionExpirer implements WebSocketHandlerDecoratorFactory {

	/** 4000번대는 서비스가 정해 쓰는 종료 코드다 */
	public static final CloseStatus TOKEN_EXPIRED = new CloseStatus(4001, "TOKEN_EXPIRED");

	private final TaskScheduler scheduler;
	private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
	private final Map<String, ScheduledFuture<?>> closings = new ConcurrentHashMap<>();

	public WebSocketSessionExpirer(@Lazy @Qualifier("messageBrokerTaskScheduler") TaskScheduler scheduler) {
		this.scheduler = scheduler;
	}

	@Override
	public WebSocketHandler decorate(WebSocketHandler handler) {
		return new WebSocketHandlerDecorator(handler) {

			@Override
			public void afterConnectionEstablished(WebSocketSession session) throws Exception {
				sessions.put(session.getId(), session);
				super.afterConnectionEstablished(session);
			}

			@Override
			public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
				sessions.remove(session.getId());
				cancel(closings.remove(session.getId()));
				super.afterConnectionClosed(session, status);
			}
		};
	}

	void closeAt(String sessionId, Instant expiresAt) {
		cancel(closings.put(sessionId, scheduler.schedule(() -> close(sessionId), expiresAt)));
		// 예약하는 사이 연결이 이미 끊겼으면 예약도 지운다
		if (!sessions.containsKey(sessionId)) {
			cancel(closings.remove(sessionId));
		}
	}

	private void close(String sessionId) {
		WebSocketSession session = sessions.get(sessionId);
		if (session == null) {
			return;
		}
		try {
			session.close(TOKEN_EXPIRED);
		} catch (IOException e) {
			log.debug("만료된 웹소켓 연결을 닫지 못했습니다: {}", sessionId, e);
		}
	}

	private void cancel(ScheduledFuture<?> closing) {
		if (closing != null) {
			closing.cancel(false);
		}
	}
}
