package com.example.packhub.domain.chat.entity;

/** 메시지 종류. SYSTEM은 "대화가 시작되었습니다." 같은 안내이고 보낸 사람이 없다 */
public enum ChatMessageType {
	TEXT,
	FILE,
	SYSTEM
}
