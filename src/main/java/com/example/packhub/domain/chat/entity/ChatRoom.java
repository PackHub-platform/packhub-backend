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
 * 채팅방. 같은 대상(게시글 또는 업체)에 같은 회원이 시작한 방은 하나다 (UNIQUE).
 * 마지막 메시지 시각·미리보기는 목록 정렬·표시용으로 방에 복사해 둔다(반정규화).
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatRoom extends BaseTimeEntity {

	private static final int PREVIEW_MAX = 200;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long chatRoomId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private ChatContextType contextType;

	/** 업체 상세에서 시작한 방. 게시글 방은 null */
	private Long companyId;

	/** 게시글 상세에서 시작한 방. 업체 방은 null */
	private Long postId;

	/** 채팅하기를 누른 회원 */
	@Column(nullable = false)
	private Long inquirerId;

	private LocalDateTime lastMessageAt;

	@Column(length = PREVIEW_MAX)
	private String lastMessagePreview;

	public static ChatRoom forPost(Long postId, Long inquirerId) {
		ChatRoom room = new ChatRoom();
		room.contextType = ChatContextType.POST;
		room.postId = postId;
		room.inquirerId = inquirerId;
		return room;
	}

	public static ChatRoom forCompany(Long companyId, Long inquirerId) {
		ChatRoom room = new ChatRoom();
		room.contextType = ChatContextType.COMPANY;
		room.companyId = companyId;
		room.inquirerId = inquirerId;
		return room;
	}

	/** 새 메시지가 오면 목록 정렬 시각과 미리보기를 바꾼다. 미리보기는 200자에서 자른다 */
	public void recordMessage(LocalDateTime sentAt, String preview) {
		this.lastMessageAt = sentAt;
		this.lastMessagePreview = preview.length() > PREVIEW_MAX ? preview.substring(0, PREVIEW_MAX) : preview;
	}
}
