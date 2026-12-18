package com.example.packhub.domain.chat.dto;

import com.example.packhub.domain.chat.entity.ChatParticipant;

/**
 * 내 채팅방 설정 (피그마 "채팅방 설정" 팝업).
 *
 * @param isInfoPublic        내 정보 공개. 켜면 상대에게 내 연락처·이메일이 보인다
 * @param notificationEnabled 이 채팅방 알림. 알림 기능은 아직 없어 값만 저장한다
 */
public record ChatRoomSettingsResponse(boolean isInfoPublic, boolean notificationEnabled) {

	public static ChatRoomSettingsResponse from(ChatParticipant participant) {
		return new ChatRoomSettingsResponse(participant.isInfoPublic(), participant.isNotificationEnabled());
	}
}
