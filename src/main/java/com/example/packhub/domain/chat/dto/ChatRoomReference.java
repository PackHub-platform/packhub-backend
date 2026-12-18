package com.example.packhub.domain.chat.dto;

import com.example.packhub.domain.chat.entity.ChatContextType;
import com.example.packhub.domain.chat.entity.ChatRoom;

/**
 * 다른 도메인(신고·관리자)이 채팅방을 가리킬 때 쓰는 최소 정보. 엔티티를 넘기지 않으려고 따로 둔다.
 *
 * @param reportedMemberId 신고자가 아닌 쪽 참여자. 신고당한 회원으로 쓴다
 */
public record ChatRoomReference(
	Long chatRoomId,
	Long reportedMemberId,
	ChatContextType contextType,
	Long postId,
	Long companyId
) {

	public static ChatRoomReference of(ChatRoom room, Long reportedMemberId) {
		return new ChatRoomReference(room.getChatRoomId(), reportedMemberId, room.getContextType(), room.getPostId(),
			room.getCompanyId());
	}
}
