package com.example.packhub.global.websocket;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** 서버가 보내는 STOMP 주소 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class StompDestinations {

	/** 채팅 알림. 회원은 앞에 /user를 붙여 구독한다 */
	public static final String CHAT_QUEUE = "/queue/chat";
}
