package com.example.packhub.domain.chat.entity;

/** 채팅을 어디서 시작했는지. 게시글 상세의 "채팅하기"면 POST, 업체 상세면 COMPANY */
public enum ChatContextType {
	POST,
	COMPANY
}
