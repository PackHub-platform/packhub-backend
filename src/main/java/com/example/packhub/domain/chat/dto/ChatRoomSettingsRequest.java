package com.example.packhub.domain.chat.dto;

/** 채팅방 설정. 바꿀 값만 보내고, 보내지 않은(null) 값은 그대로 둔다 */
public record ChatRoomSettingsRequest(Boolean isInfoPublic, Boolean notificationEnabled) {
}
