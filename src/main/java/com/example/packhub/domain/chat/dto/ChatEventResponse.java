package com.example.packhub.domain.chat.dto;

/**
 * 웹소켓(/user/queue/chat)으로 받는 채팅 알림.
 *
 * @param message                   MESSAGE일 때 새 메시지. READ면 null
 * @param opponentLastReadMessageId READ일 때 상대가 마지막으로 읽은 메시지 번호. 내 메시지 번호가 이 값 이하면 "읽음"이다. MESSAGE면 null
 */
public record ChatEventResponse(
	ChatEventType type,
	Long chatRoomId,
	ChatMessageResponse message,
	Long opponentLastReadMessageId
) {

	public static ChatEventResponse message(ChatMessageResponse message) {
		return new ChatEventResponse(ChatEventType.MESSAGE, message.chatRoomId(), message, null);
	}

	public static ChatEventResponse read(Long chatRoomId, Long opponentLastReadMessageId) {
		return new ChatEventResponse(ChatEventType.READ, chatRoomId, null, opponentLastReadMessageId);
	}
}
