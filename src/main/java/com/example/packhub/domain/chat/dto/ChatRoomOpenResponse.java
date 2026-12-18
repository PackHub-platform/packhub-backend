package com.example.packhub.domain.chat.dto;

/**
 * @param created 새로 만든 방이면 true, 같은 대상에 전에 만든 방을 다시 연 것이면 false
 */
public record ChatRoomOpenResponse(Long chatRoomId, boolean created) {
}
