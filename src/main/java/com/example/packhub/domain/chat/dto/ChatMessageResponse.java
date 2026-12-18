package com.example.packhub.domain.chat.dto;

import com.example.packhub.domain.chat.entity.ChatMessage;
import com.example.packhub.domain.chat.entity.ChatMessageType;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 메시지 하나. 폴링으로 받을 때도, 보낸 직후 응답도, 나중에 웹소켓으로 받을 때도 이 모양이다.
 *
 * @param senderId 보낸 회원. 안내(SYSTEM) 메시지는 null
 * @param mine     내가 보낸 메시지면 true
 * @param content  글자·안내 메시지의 내용. 파일 메시지는 null
 * @param file     파일 메시지의 파일. 글자·안내 메시지는 null
 */
public record ChatMessageResponse(
	Long chatMessageId,
	Long chatRoomId,
	Long senderId,
	boolean mine,
	ChatMessageType messageType,
	String content,
	ChatFileResponse file,
	LocalDateTime createdAt
) {

	public static ChatMessageResponse of(ChatMessage message, Long memberId, ChatFileResponse file) {
		return new ChatMessageResponse(message.getChatMessageId(), message.getChatRoomId(), message.getSenderId(),
			Objects.equals(message.getSenderId(), memberId), message.getMessageType(), message.getContent(), file,
			message.getCreatedAt());
	}
}
