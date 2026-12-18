package com.example.packhub.domain.chat.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 채팅하기. 게시글 상세에서 누르면 postId만, 업체 상세에서 누르면 companyId만 보낸다.
 */
public record ChatRoomOpenRequest(
	@Schema(description = "게시글 상세에서 시작할 때 글 번호", example = "12") Long postId,
	@Schema(description = "업체 상세에서 시작할 때 업체 번호", example = "3") Long companyId
) {

	/** 둘 중 정확히 하나만 보냈는지 */
	public boolean hasOneTarget() {
		return (postId == null) != (companyId == null);
	}
}
