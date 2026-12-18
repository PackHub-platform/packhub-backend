package com.example.packhub.domain.chat.dto;

/**
 * 채팅방 머리글과 내 설정.
 *
 * @param room                      목록 한 줄과 같은 정보
 * @param settings                  내 채팅방 설정
 * @param opponentLastReadMessageId 상대가 마지막으로 읽은 메시지 번호. 내 메시지 번호가 이 값 이하면 "읽음"이다. 아직 안 읽었으면 null
 */
public record ChatRoomDetailResponse(
	ChatRoomSummaryResponse room,
	ChatRoomSettingsResponse settings,
	Long opponentLastReadMessageId
) {
}
