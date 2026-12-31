package com.example.packhub.domain.chat.dto;

import com.example.packhub.domain.chat.entity.ChatContextType;
import com.example.packhub.domain.post.entity.PostType;
import java.time.LocalDateTime;

/**
 * 채팅방 목록 한 줄 (피그마 채팅 왼쪽 목록). "의뢰: 지퍼파우치 제작"은 postType과 postTitle로 그린다.
 *
 * @param postId      게시글에서 시작한 방의 글. 업체 방은 null
 * @param postType    REQUEST(의뢰)·OUTSOURCING(외주)·JOB_OFFER(구인)·JOB_SEEK(구직)·TRADE_SELL(팔기)·TRADE_BUY(사기). 업체 방은 null
 * @param postTitle   글 제목. 업체 방이거나 글이 지워졌으면 null
 * @param companyId   업체에서 시작한 방의 업체. 게시글 방은 null
 * @param companyName 업체에서 시작한 방의 업체명. 게시글 방은 null
 * @param unreadCount 내가 안 읽은 메시지 수. 내가 보낸 것과 안내 메시지는 세지 않는다
 * @param blocked     내가 이 방에서 상대를 차단했으면 true. 상대가 나를 차단한 것은 알려 주지 않는다
 */
public record ChatRoomSummaryResponse(
	Long chatRoomId,
	ChatContextType contextType,
	Long postId,
	PostType postType,
	String postTitle,
	Long companyId,
	String companyName,
	ChatOpponentResponse opponent,
	String lastMessagePreview,
	LocalDateTime lastMessageAt,
	long unreadCount,
	boolean blocked
) {
}
