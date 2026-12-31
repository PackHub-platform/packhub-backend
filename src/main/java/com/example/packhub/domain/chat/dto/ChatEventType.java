package com.example.packhub.domain.chat.dto;

public enum ChatEventType {
	/** 새 메시지 (안내 메시지 포함) */
	MESSAGE,
	/** 상대가 메시지를 읽음 */
	READ
}
