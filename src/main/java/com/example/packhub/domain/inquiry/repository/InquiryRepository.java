package com.example.packhub.domain.inquiry.repository;

import com.example.packhub.domain.inquiry.entity.Inquiry;
import com.example.packhub.domain.inquiry.entity.InquiryStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InquiryRepository extends JpaRepository<Inquiry, Long> {

	/**
	 * 삭제되지 않은 문의 목록. 정렬은 Pageable로 받는다.
	 *
	 * @param memberId 문의한 회원. null이면 전체 (관리자)
	 * @param status   처리 상태. null이면 전체
	 * @param keyword  제목·내용에 쓸 LIKE 패턴('!'로 이스케이프). null이면 검색어 조건 없음
	 */
	@Query("""
		SELECT i FROM Inquiry i
		WHERE i.deletedAt IS NULL
		  AND (:memberId IS NULL OR i.memberId = :memberId)
		  AND (:status IS NULL OR i.status = :status)
		  AND (:keyword IS NULL OR i.title LIKE :keyword ESCAPE '!' OR i.content LIKE :keyword ESCAPE '!')
		""")
	Page<Inquiry> search(@Param("memberId") Long memberId, @Param("status") InquiryStatus status,
		@Param("keyword") String keyword, Pageable pageable);

	Optional<Inquiry> findByInquiryIdAndDeletedAtIsNull(Long inquiryId);

	Optional<Inquiry> findByInquiryIdAndMemberIdAndDeletedAtIsNull(Long inquiryId, Long memberId);

	/** 같은 회원이 바로 전에 접수한 문의 (이전 글) */
	Optional<Inquiry> findFirstByMemberIdAndInquiryIdLessThanAndDeletedAtIsNullOrderByInquiryIdDesc(Long memberId,
		Long inquiryId);

	/** 같은 회원이 바로 뒤에 접수한 문의 (다음 글) */
	Optional<Inquiry> findFirstByMemberIdAndInquiryIdGreaterThanAndDeletedAtIsNullOrderByInquiryIdAsc(Long memberId,
		Long inquiryId);
}
