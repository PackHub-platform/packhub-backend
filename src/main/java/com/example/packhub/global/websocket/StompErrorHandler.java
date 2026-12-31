package com.example.packhub.global.websocket;

import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.StompSubProtocolErrorHandler;

/**
 * 거절한 STOMP 명령에 ERROR로 답한다. message 헤더에 REST와 같은 에러 코드(TOKEN_EXPIRED 등), 본문에 안내 문구를 넣는다.
 * 우리가 던진 예외가 아니면 내부 내용이 나가지 않게 INTERNAL_SERVER_ERROR로만 알린다. ERROR를 보낸 뒤 연결은 끊긴다(STOMP 규칙).
 */
@Slf4j
@Component
public class StompErrorHandler extends StompSubProtocolErrorHandler {

	@Override
	public Message<byte[]> handleClientMessageProcessingError(Message<byte[]> clientMessage, Throwable ex) {
		ErrorCode errorCode = findErrorCode(ex);
		StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.ERROR);
		accessor.setMessage(errorCode.name());
		accessor.setLeaveMutable(true);
		return MessageBuilder.createMessage(errorCode.getMessage().getBytes(StandardCharsets.UTF_8),
			accessor.getMessageHeaders());
	}

	private ErrorCode findErrorCode(Throwable ex) {
		for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
			if (cause instanceof BusinessException businessException) {
				return businessException.getErrorCode();
			}
		}
		log.warn("웹소켓 명령을 처리하지 못했습니다: {}", ex.toString());
		return ErrorCode.INTERNAL_SERVER_ERROR;
	}
}
