package com.example.packhub.domain.chat.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * 메시지 보내기. 글자는 content만, 파일은 fileId만 보낸다 (둘 다 보내거나 둘 다 비우면 400).
 * 파일은 chat-file(CHAT_FILE) 용도로 먼저 올린 뒤 그 번호를 보낸다.
 */
public record ChatMessageSendRequest(
	@Schema(description = "글자 메시지, 최대 1000자", example = "샘플 제작 일정 문의드립니다.") @Size(max = 1000) String content,
	@Schema(description = "파일 메시지의 파일 번호", example = "41") Long fileId
) {

	/** 앞뒤 공백을 뺀 글자. 비었으면 null */
	public String trimmedContent() {
		if (content == null || content.isBlank()) {
			return null;
		}
		return content.strip();
	}
}
