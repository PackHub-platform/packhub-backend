package com.example.packhub.domain.post.repository;

import com.example.packhub.domain.post.entity.PostJobQualification;
import com.example.packhub.domain.post.entity.QualificationType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostJobQualificationRepository extends JpaRepository<PostJobQualification, Long> {

	/** 상세. 저장한 순서(기술 → 자격, 각각 입력한 순서)대로다 */
	List<PostJobQualification> findByPostIdOrderByPostJobQualificationIdAsc(Long postId);

	/** 목록 카드의 기술 한 줄을 채울 때. 한 페이지 글을 한 번에 가져온다 */
	List<PostJobQualification> findByPostIdInAndQualTypeOrderByPostIdAscSortOrderAsc(Collection<Long> postIds,
		QualificationType qualType);

	/** 수정할 때 기존 행을 지운다. 새 행을 넣기 전에 바로 실행되도록 쿼리로 지운다 */
	@Modifying
	@Query("DELETE FROM PostJobQualification e WHERE e.postId = :postId")
	void deleteByPostId(@Param("postId") Long postId);
}
