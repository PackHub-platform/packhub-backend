package com.example.packhub.global.websocket;

import java.security.Principal;

/** 웹소켓 연결의 주인. 이름이 회원 ID라, 회원 ID로 그 회원의 모든 연결(여러 탭·기기)에 보낼 수 있다 */
public record StompPrincipal(Long memberId) implements Principal {

	@Override
	public String getName() {
		return String.valueOf(memberId);
	}
}
