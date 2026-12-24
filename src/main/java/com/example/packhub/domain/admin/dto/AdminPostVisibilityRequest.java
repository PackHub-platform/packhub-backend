package com.example.packhub.domain.admin.dto;

import com.example.packhub.domain.post.entity.PostVisibility;
import jakarta.validation.constraints.NotNull;

/**
 * 관리자 게시글 노출 변경 (15-7).
 *
 * @param visibility HIDDEN(숨김), VISIBLE(숨김 해제)
 */
public record AdminPostVisibilityRequest(@NotNull PostVisibility visibility) {
}
