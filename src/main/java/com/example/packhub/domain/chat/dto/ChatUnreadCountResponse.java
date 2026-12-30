package com.example.packhub.domain.chat.dto;

/** @param unreadRoomCount 안 읽은 메시지가 하나라도 있는 내 대화방 수 (메시지 수가 아니다) */
public record ChatUnreadCountResponse(long unreadRoomCount) {
}
