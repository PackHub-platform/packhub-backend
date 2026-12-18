package com.example.packhub.domain.chat.dto;

import java.util.List;

/**
 * 메시지 목록. 항상 오래된 것부터(위에서 아래로) 준다.
 *
 * @param hasMore                   요청한 개수만큼 꽉 찼으면 true. 같은 방향으로 한 번 더 부르면 이어서 받는다
 * @param opponentLastReadMessageId 상대가 마지막으로 읽은 메시지 번호. 내 메시지 번호가 이 값 이하면 "읽음"이다. 아직 안 읽었으면 null
 */
public record ChatMessageListResponse(
	List<ChatMessageResponse> messages,
	boolean hasMore,
	Long opponentLastReadMessageId
) {
}
