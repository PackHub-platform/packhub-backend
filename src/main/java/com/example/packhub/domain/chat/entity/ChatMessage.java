package com.example.packhub.domain.chat.entity;

import com.example.packhub.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 채팅 메시지. 번호(chatMessageId)가 보낸 순서라, 새 메시지는 "마지막으로 받은 번호보다 큰 것"으로 찾는다.
 * 글자 메시지는 content만, 파일 메시지는 fileId만 있다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatMessage extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long chatMessageId;

	@Column(nullable = false)
	private Long chatRoomId;

	/** 보낸 회원. 시스템 메시지는 null */
	private Long senderId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private ChatMessageType messageType;

	@Column(columnDefinition = "TEXT")
	private String content;

	private Long fileId;

	/** 메시지 삭제는 이번 범위에 없어 쓰지 않는다 */
	private LocalDateTime deletedAt;

	public static ChatMessage text(Long chatRoomId, Long senderId, String content) {
		ChatMessage message = new ChatMessage();
		message.chatRoomId = chatRoomId;
		message.senderId = senderId;
		message.messageType = ChatMessageType.TEXT;
		message.content = content;
		return message;
	}

	public static ChatMessage file(Long chatRoomId, Long senderId, Long fileId) {
		ChatMessage message = new ChatMessage();
		message.chatRoomId = chatRoomId;
		message.senderId = senderId;
		message.messageType = ChatMessageType.FILE;
		message.fileId = fileId;
		return message;
	}

	public static ChatMessage system(Long chatRoomId, String content) {
		ChatMessage message = new ChatMessage();
		message.chatRoomId = chatRoomId;
		message.messageType = ChatMessageType.SYSTEM;
		message.content = content;
		return message;
	}
}
