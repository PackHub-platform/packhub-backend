package com.example.packhub.domain.post.repository;

import com.example.packhub.domain.post.entity.PostCategory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostCategoryRepository extends JpaRepository<PostCategory, Long> {

	/** 글이 고른 카테고리. 저장한 순서(등록할 때 보낸 순서)대로다 */
	List<PostCategory> findByPostIdOrderByPostCategoryIdAsc(Long postId);

	/** 수정할 때 기존 행을 지운다. 새 행을 넣기 전에 바로 실행되도록 쿼리로 지운다 */
	@Modifying
	@Query("DELETE FROM PostCategory c WHERE c.postId = :postId")
	void deleteByPostId(@Param("postId") Long postId);
}
