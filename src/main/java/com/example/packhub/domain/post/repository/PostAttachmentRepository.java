package com.example.packhub.domain.post.repository;

import com.example.packhub.domain.post.entity.PostAttachment;
import com.example.packhub.domain.post.entity.AttachType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostAttachmentRepository extends JpaRepository<PostAttachment, Long> {

	/** 화면에 보여 줄 순서대로 */
	List<PostAttachment> findByPostIdOrderBySortOrderAsc(Long postId);

	/** 목록 카드의 대표 사진을 찾을 때. 글마다 화면 순서대로라, 글별 첫 행이 대표 사진이다 */
	List<PostAttachment> findByPostIdInAndAttachTypeOrderByPostIdAscSortOrderAsc(Collection<Long> postIds,
		AttachType attachType);

	/** 수정할 때 기존 첨부를 지운다. 새 행을 넣기 전에 바로 실행되도록 쿼리로 지운다 */
	@Modifying
	@Query("DELETE FROM PostAttachment a WHERE a.postId = :postId")
	void deleteByPostId(@Param("postId") Long postId);
}
