package com.example.packhub.domain.post.service;

import com.example.packhub.domain.post.dto.PostReference;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostVisibility;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 신고(14)·관리자(15)가 호출하는 게시글 기능. 작성자 검사를 하지 않으므로 컨트롤러에서 바로 부르지 않고,
 * 관리자 권한(/api/v1/admin/**)이나 신고 흐름을 거친 서비스에서만 부른다.
 * 노션 "기말 시연 범위" 원칙: 다른 담당자는 Post 테이블에 직접 쓰지 않고 이 메서드를 호출한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostModerationService {

	private final PostRepository postRepository;

	/**
	 * 14-1 신고하기. 신고할 수 있는 글인지 확인하고 작성자 등 최소 정보를 돌려준다.
	 * 없거나 삭제된 글, 이미 숨긴 글(사용자에게 안 보이는 글)은 404 POST_NOT_FOUND.
	 */
	public PostReference getReportTarget(Long postId) {
		return postRepository.findById(postId)
			.filter(post -> post.getDeletedAt() == null && post.getVisibility() == PostVisibility.VISIBLE)
			.map(PostReference::from)
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
	}

	/**
	 * 15-5 신고 처리·15-7 게시글 관리 화면에서 글 정보를 보여 줄 때. 숨긴 글도 찾는다.
	 * 없거나 삭제된 글은 404 POST_NOT_FOUND.
	 */
	public PostReference getPost(Long postId) {
		return PostReference.from(findNotDeleted(postId));
	}

	/**
	 * 15-5·15-7 게시글 숨김. 목록·상세에서 안 보이고, 작성자의 내 게시글 목록에는 visibility = HIDDEN으로 보인다.
	 * 없거나 삭제된 글은 404 POST_NOT_FOUND, 이미 숨긴 글은 409 INVALID_POST_VISIBILITY_TRANSITION.
	 */
	@Transactional
	public PostReference hide(Long postId) {
		return changeVisibility(postId, PostVisibility.HIDDEN);
	}

	/** 15-7 숨김 해제. 이미 보이는 글은 409 INVALID_POST_VISIBILITY_TRANSITION */
	@Transactional
	public PostReference unhide(Long postId) {
		return changeVisibility(postId, PostVisibility.VISIBLE);
	}

	/**
	 * 15-5·15-7 게시글 삭제. 작성자 삭제와 같게 삭제 표시(deletedAt)만 하고 되돌릴 수 없다.
	 * 없거나 이미 삭제된 글은 404 POST_NOT_FOUND.
	 */
	@Transactional
	public void delete(Long postId) {
		findNotDeletedForUpdate(postId).delete(LocalDateTime.now());
	}

	private PostReference changeVisibility(Long postId, PostVisibility visibility) {
		Post post = findNotDeletedForUpdate(postId);
		if (post.getVisibility() == visibility) {
			throw new BusinessException(ErrorCode.INVALID_POST_VISIBILITY_TRANSITION);
		}
		post.changeVisibility(visibility);
		return PostReference.from(post);
	}

	private Post findNotDeleted(Long postId) {
		return postRepository.findById(postId)
			.filter(post -> post.getDeletedAt() == null)
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
	}

	/** 작성자의 마감·수정과 동시에 바뀌지 않도록 행을 잠그고 찾는다 */
	private Post findNotDeletedForUpdate(Long postId) {
		return postRepository.findForUpdateByPostIdAndDeletedAtIsNull(postId)
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
	}
}
