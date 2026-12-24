package com.example.packhub.domain.admin.service;

import com.example.packhub.domain.admin.dto.AdminPostResponse;
import com.example.packhub.domain.post.entity.PostVisibility;
import com.example.packhub.domain.post.service.PostModerationService;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 관리자 게시글 관리 (15-7). Post 테이블(승완)에는 직접 쓰지 않고 PostModerationService를 부른다.
 * 트랜잭션을 걸지 않는다: 숨김·해제는 PostModerationService가 각자 트랜잭션으로 처리하고, 이미 그 상태라 409가 나면
 * 그 트랜잭션이 끝난 뒤 여기서 잡아 성공으로 본다 (같은 트랜잭션 안에서 잡으면 롤백 전용이 되어 응답이 실패한다).
 */
@Service
@RequiredArgsConstructor
public class AdminPostService {

	private final PostModerationService postModerationService;

	/**
	 * 숨김·숨김 해제. 이미 그 상태면 바꾸지 않고 성공이다 (여러 번 보내도 결과가 같다).
	 *
	 * @throws BusinessException POST_NOT_FOUND(없거나 삭제된 글)
	 */
	public AdminPostResponse changeVisibility(Long postId, PostVisibility visibility) {
		try {
			if (visibility == PostVisibility.HIDDEN) {
				postModerationService.hide(postId);
			} else {
				postModerationService.unhide(postId);
			}
		} catch (BusinessException e) {
			if (e.getErrorCode() != ErrorCode.INVALID_POST_VISIBILITY_TRANSITION) {
				throw e;
			}
		}
		return AdminPostResponse.from(postModerationService.getPost(postId));
	}

	/**
	 * 삭제. 삭제 표시만 하고 되돌릴 수 없다.
	 *
	 * @throws BusinessException POST_NOT_FOUND(없거나 이미 삭제된 글)
	 */
	public void delete(Long postId) {
		postModerationService.delete(postId);
	}
}
