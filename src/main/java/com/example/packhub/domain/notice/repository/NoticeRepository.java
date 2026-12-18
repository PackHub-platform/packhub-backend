package com.example.packhub.domain.notice.repository;

import com.example.packhub.domain.notice.entity.Notice;
import com.example.packhub.domain.notice.entity.NoticeStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NoticeRepository extends JpaRepository<Notice, Long> {

	/**
	 * 삭제되지 않은 공지 목록. 정렬은 Pageable로 받는다.
	 *
	 * @param status  게시 상태. null이면 전체
	 * @param keyword 제목·내용에 쓸 LIKE 패턴('!'로 이스케이프). null이면 검색어 조건 없음
	 */
	@Query("""
		SELECT n FROM Notice n
		WHERE n.deletedAt IS NULL
		  AND (:status IS NULL OR n.status = :status)
		  AND (:keyword IS NULL OR n.title LIKE :keyword ESCAPE '!' OR n.content LIKE :keyword ESCAPE '!')
		""")
	Page<Notice> search(@Param("status") NoticeStatus status, @Param("keyword") String keyword, Pageable pageable);

	Optional<Notice> findByNoticeIdAndDeletedAtIsNull(Long noticeId);

	Optional<Notice> findByNoticeIdAndStatusAndDeletedAtIsNull(Long noticeId, NoticeStatus status);

	/** 바로 전에 등록된 공지 (이전 글) */
	Optional<Notice> findFirstByNoticeIdLessThanAndStatusAndDeletedAtIsNullOrderByNoticeIdDesc(Long noticeId,
		NoticeStatus status);

	/** 바로 뒤에 등록된 공지 (다음 글) */
	Optional<Notice> findFirstByNoticeIdGreaterThanAndStatusAndDeletedAtIsNullOrderByNoticeIdAsc(Long noticeId,
		NoticeStatus status);
}
