package com.example.packhub.domain.post.repository;

import com.example.packhub.domain.company.entity.CertificationType;
import com.example.packhub.domain.filter.entity.JobCondition;
import com.example.packhub.domain.filter.entity.ProductionCondition;
import com.example.packhub.domain.filter.entity.Region;
import com.example.packhub.domain.filter.entity.TradeCondition;
import com.example.packhub.domain.post.dto.JobSummaryResponse;
import com.example.packhub.domain.post.dto.OutsourcingSummaryResponse;
import com.example.packhub.domain.post.dto.RequestSummaryResponse;
import com.example.packhub.domain.post.dto.TradeSummaryResponse;
import com.example.packhub.domain.post.entity.PostStatus;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostType;
import com.example.packhub.domain.post.entity.PostVisibility;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostRepository extends JpaRepository<Post, Long> {

	/**
	 * 회원 탈퇴(10-6): 이 회원이 쓴 글을 모두 삭제 표시한다. 이미 지운 글은 그대로 둔다.
	 * 작업 공간을 비우지 않는다(clearAutomatically 없음). 비우면 탈퇴 트랜잭션이 먼저 읽은 회원 엔티티가 떨어져 나가 탈퇴 상태가 저장되지 않는다.
	 */
	@Modifying(flushAutomatically = true)
	@Query("UPDATE Post p SET p.deletedAt = :now WHERE p.memberId = :memberId AND p.deletedAt IS NULL")
	int deleteAllByWriter(@Param("memberId") Long memberId, @Param("now") LocalDateTime now);

	/** 삭제하지 않았고 노출 상태가 맞는 게시글 (종류까지 맞아야 한다) */
	Optional<Post> findByPostIdAndPostTypeAndVisibilityAndDeletedAtIsNull(Long postId, PostType postType,
		PostVisibility visibility);

	/** 삭제하지 않았고 노출 상태가 맞는 게시글이 있는지 (관심 등록용, 종류·마감 여부는 보지 않는다) */
	boolean existsByPostIdAndVisibilityAndDeletedAtIsNull(Long postId, PostVisibility visibility);

	/**
	 * 작성자가 바꾸는 기능(수정·상태 변경·삭제)용. 삭제하지 않은 글이면 숨김 상태여도 찾는다.
	 * 같은 글에 요청이 동시에 와도 차례대로 처리되도록 행을 잠그고 조회한다 (업체 수정과 같은 방식)
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Post> findForUpdateByPostIdAndDeletedAtIsNull(Long postId);

	/**
	 * 수정 시각만 갱신한다. 의뢰 전용 칸·첨부만 바뀌면 Post 행이 바뀌지 않아 updatedAt이 자동으로 갱신되지 않기 때문에 쓴다
	 */
	@Modifying
	@Query("UPDATE Post p SET p.updatedAt = :now WHERE p.postId = :postId")
	void touch(@Param("postId") Long postId, @Param("now") LocalDateTime now);

	/**
	 * 내 게시글 (마이페이지 10-1). 삭제한 글은 빼고, 관리자가 숨긴 글은 보여 준다. 최근에 쓴 글 먼저.
	 *
	 * @param postType null이면 모든 종류
	 * @param status   null이면 모든 상태
	 */
	@Query("""
		SELECT p FROM Post p
		WHERE p.memberId = :memberId AND p.deletedAt IS NULL
		  AND (:postType IS NULL OR p.postType = :postType)
		  AND (:status IS NULL OR p.status = :status)
		ORDER BY p.createdAt DESC, p.postId DESC
		""")
	Page<Post> findMyPosts(@Param("memberId") Long memberId, @Param("postType") PostType postType,
		@Param("status") PostStatus status, Pageable pageable);

	/**
	 * 의뢰 목록 카드. 게시 중(OPEN)이고 노출 중이며 삭제하지 않은 의뢰만 찾는다.
	 * 카드에 필요한 값이 세 테이블(Post·PostRequest·Company)에 나뉘어 있어서 postId·companyId로 이어 붙인다.
	 *
	 * @param keyword       의뢰 제목·업체명에 쓸 LIKE 패턴('!'로 이스케이프). null이면 검색어 조건 없음
	 * @param allCategories true면 카테고리 조건 없음
	 * @param categoryIds   의뢰가 고른 카테고리(소분류) 중 하나라도 이 안에 있어야 한다. EXISTS로 찾아서 여러 개가 맞아도 한 번만 나온다
	 * @param regions       의뢰의 지역 중 하나라도 이 안에 있으면 찾는다. 의뢰가 전국(NATIONWIDE)을 골랐으면 어느 지역으로 찾아도 나온다
	 * @param conditions    의뢰에 필요한 제작·거래 조건 중 하나라도 이 안에 있어야 한다
	 * @param certTypes     의뢰에 필요한 인증 중 하나라도 이 안에 있어야 한다
	 * @param sort          PostSort 이름. 납기 정렬이면 희망납기가 today보다 앞선(지난) 의뢰를 맨 뒤로 보낸다
	 */
	@Query(value = """
		SELECT new com.example.packhub.domain.post.dto.RequestSummaryResponse(
		       p.postId, p.title, c.companyId, c.industry, c.name, pr.quantity, pr.quantityUnit, pr.desiredDeliveryDate, p.createdAt)
		FROM Post p
		JOIN PostRequest pr ON pr.postId = p.postId
		JOIN Company c ON c.companyId = p.companyId
		WHERE p.postType = com.example.packhub.domain.post.entity.PostType.REQUEST
		  AND p.status = com.example.packhub.domain.post.entity.PostStatus.OPEN
		  AND p.visibility = com.example.packhub.domain.post.entity.PostVisibility.VISIBLE
		  AND p.deletedAt IS NULL
		  AND (:keyword IS NULL OR p.title LIKE :keyword ESCAPE '!' OR c.name LIKE :keyword ESCAPE '!')
		  AND (:allCategories = TRUE OR EXISTS (
		    SELECT 1 FROM PostCategory pc WHERE pc.postId = p.postId AND pc.categoryId IN :categoryIds))
		  AND (:allRegions = TRUE OR EXISTS (
		    SELECT 1 FROM PostRegion rg WHERE rg.postId = p.postId
		    AND (rg.region IN :regions OR rg.region = com.example.packhub.domain.filter.entity.Region.NATIONWIDE)))
		  AND (:allConditions = TRUE OR EXISTS (
		    SELECT 1 FROM PostProductionCondition pcd WHERE pcd.postId = p.postId AND pcd.productionCondition IN :conditions))
		  AND (:allCertTypes = TRUE OR EXISTS (
		    SELECT 1 FROM PostCertification ct WHERE ct.postId = p.postId AND ct.certType IN :certTypes))
		ORDER BY
		  CASE WHEN :sort <> 'LATEST' AND pr.desiredDeliveryDate < :today THEN 1 ELSE 0 END,
		  CASE WHEN :sort = 'DELIVERY_ASC' THEN pr.desiredDeliveryDate END ASC,
		  CASE WHEN :sort = 'DELIVERY_DESC' THEN pr.desiredDeliveryDate END DESC,
		  p.createdAt DESC, p.postId DESC
		""",
		countQuery = """
		SELECT COUNT(p)
		FROM Post p
		JOIN Company c ON c.companyId = p.companyId
		WHERE p.postType = com.example.packhub.domain.post.entity.PostType.REQUEST
		  AND p.status = com.example.packhub.domain.post.entity.PostStatus.OPEN
		  AND p.visibility = com.example.packhub.domain.post.entity.PostVisibility.VISIBLE
		  AND p.deletedAt IS NULL
		  AND (:keyword IS NULL OR p.title LIKE :keyword ESCAPE '!' OR c.name LIKE :keyword ESCAPE '!')
		  AND (:allCategories = TRUE OR EXISTS (
		    SELECT 1 FROM PostCategory pc WHERE pc.postId = p.postId AND pc.categoryId IN :categoryIds))
		  AND (:allRegions = TRUE OR EXISTS (
		    SELECT 1 FROM PostRegion rg WHERE rg.postId = p.postId
		    AND (rg.region IN :regions OR rg.region = com.example.packhub.domain.filter.entity.Region.NATIONWIDE)))
		  AND (:allConditions = TRUE OR EXISTS (
		    SELECT 1 FROM PostProductionCondition pcd WHERE pcd.postId = p.postId AND pcd.productionCondition IN :conditions))
		  AND (:allCertTypes = TRUE OR EXISTS (
		    SELECT 1 FROM PostCertification ct WHERE ct.postId = p.postId AND ct.certType IN :certTypes))
		""")
	Page<RequestSummaryResponse> searchRequests(@Param("keyword") String keyword,
		@Param("allCategories") boolean allCategories, @Param("categoryIds") Collection<Long> categoryIds,
		@Param("allRegions") boolean allRegions, @Param("regions") Collection<Region> regions,
		@Param("allConditions") boolean allConditions, @Param("conditions") Collection<ProductionCondition> conditions,
		@Param("allCertTypes") boolean allCertTypes, @Param("certTypes") Collection<CertificationType> certTypes,
		@Param("sort") String sort, @Param("today") LocalDate today, Pageable pageable);

	/**
	 * 외주 목록 카드 (8-1). 의뢰 목록(searchRequests)과 조건·정렬 규칙이 같고, 붙이는 전용 테이블만 PostOutsourcing이다.
	 * 납기 정렬은 납기예정(desiredDeliveryDate) 기준이다.
	 */
	@Query(value = """
		SELECT new com.example.packhub.domain.post.dto.OutsourcingSummaryResponse(
		       p.postId, p.title, c.companyId, c.name, po.requiredProcess, po.fabricWidth, po.workQuantity,
		       po.desiredDeliveryDate, p.createdAt)
		FROM Post p
		JOIN PostOutsourcing po ON po.postId = p.postId
		JOIN Company c ON c.companyId = p.companyId
		WHERE p.postType = com.example.packhub.domain.post.entity.PostType.OUTSOURCING
		  AND p.status = com.example.packhub.domain.post.entity.PostStatus.OPEN
		  AND p.visibility = com.example.packhub.domain.post.entity.PostVisibility.VISIBLE
		  AND p.deletedAt IS NULL
		  AND (:keyword IS NULL OR p.title LIKE :keyword ESCAPE '!' OR c.name LIKE :keyword ESCAPE '!')
		  AND (:allCategories = TRUE OR EXISTS (
		    SELECT 1 FROM PostCategory pc WHERE pc.postId = p.postId AND pc.categoryId IN :categoryIds))
		  AND (:allRegions = TRUE OR EXISTS (
		    SELECT 1 FROM PostRegion rg WHERE rg.postId = p.postId
		    AND (rg.region IN :regions OR rg.region = com.example.packhub.domain.filter.entity.Region.NATIONWIDE)))
		  AND (:allConditions = TRUE OR EXISTS (
		    SELECT 1 FROM PostProductionCondition pcd WHERE pcd.postId = p.postId AND pcd.productionCondition IN :conditions))
		  AND (:allCertTypes = TRUE OR EXISTS (
		    SELECT 1 FROM PostCertification ct WHERE ct.postId = p.postId AND ct.certType IN :certTypes))
		ORDER BY
		  CASE WHEN :sort <> 'LATEST' AND po.desiredDeliveryDate < :today THEN 1 ELSE 0 END,
		  CASE WHEN :sort = 'DELIVERY_ASC' THEN po.desiredDeliveryDate END ASC,
		  CASE WHEN :sort = 'DELIVERY_DESC' THEN po.desiredDeliveryDate END DESC,
		  p.createdAt DESC, p.postId DESC
		""",
		countQuery = """
		SELECT COUNT(p)
		FROM Post p
		JOIN Company c ON c.companyId = p.companyId
		WHERE p.postType = com.example.packhub.domain.post.entity.PostType.OUTSOURCING
		  AND p.status = com.example.packhub.domain.post.entity.PostStatus.OPEN
		  AND p.visibility = com.example.packhub.domain.post.entity.PostVisibility.VISIBLE
		  AND p.deletedAt IS NULL
		  AND (:keyword IS NULL OR p.title LIKE :keyword ESCAPE '!' OR c.name LIKE :keyword ESCAPE '!')
		  AND (:allCategories = TRUE OR EXISTS (
		    SELECT 1 FROM PostCategory pc WHERE pc.postId = p.postId AND pc.categoryId IN :categoryIds))
		  AND (:allRegions = TRUE OR EXISTS (
		    SELECT 1 FROM PostRegion rg WHERE rg.postId = p.postId
		    AND (rg.region IN :regions OR rg.region = com.example.packhub.domain.filter.entity.Region.NATIONWIDE)))
		  AND (:allConditions = TRUE OR EXISTS (
		    SELECT 1 FROM PostProductionCondition pcd WHERE pcd.postId = p.postId AND pcd.productionCondition IN :conditions))
		  AND (:allCertTypes = TRUE OR EXISTS (
		    SELECT 1 FROM PostCertification ct WHERE ct.postId = p.postId AND ct.certType IN :certTypes))
		""")
	Page<OutsourcingSummaryResponse> searchOutsourcings(@Param("keyword") String keyword,
		@Param("allCategories") boolean allCategories, @Param("categoryIds") Collection<Long> categoryIds,
		@Param("allRegions") boolean allRegions, @Param("regions") Collection<Region> regions,
		@Param("allConditions") boolean allConditions, @Param("conditions") Collection<ProductionCondition> conditions,
		@Param("allCertTypes") boolean allCertTypes, @Param("certTypes") Collection<CertificationType> certTypes,
		@Param("sort") String sort, @Param("today") LocalDate today, Pageable pageable);

	/**
	 * 중고장터 목록 카드 (7-1-a 판매, 7-1-b 구매). 의뢰·외주와 달리 거래중(OPEN)과 판매완료(CLOSED)를 모두 보여 준다 (임시저장은 빼고).
	 * 일반회원 글은 업체가 없어서 Company를 잇지 않고, 검색어는 제목에서만 찾는다.
	 *
	 * @param postType   TRADE_SELL(판매 탭) 또는 TRADE_BUY(구매 탭)
	 * @param conditions 글이 고른 상품상태·거래조건 중 하나라도 이 안에 있어야 한다
	 * @param sort       TradeSort 이름
	 */
	@Query(value = """
		SELECT new com.example.packhub.domain.post.dto.TradeSummaryResponse(
		       p.postId, p.title, p.status, pt.itemCondition, pt.price, pt.tradeRegion, p.createdAt)
		FROM Post p
		JOIN PostTrade pt ON pt.postId = p.postId
		WHERE p.postType = :postType
		  AND p.status IN (com.example.packhub.domain.post.entity.PostStatus.OPEN,
		                   com.example.packhub.domain.post.entity.PostStatus.CLOSED)
		  AND p.visibility = com.example.packhub.domain.post.entity.PostVisibility.VISIBLE
		  AND p.deletedAt IS NULL
		  AND (:keyword IS NULL OR p.title LIKE :keyword ESCAPE '!')
		  AND (:allCategories = TRUE OR EXISTS (
		    SELECT 1 FROM PostCategory pc WHERE pc.postId = p.postId AND pc.categoryId IN :categoryIds))
		  AND (:allRegions = TRUE OR EXISTS (
		    SELECT 1 FROM PostRegion rg WHERE rg.postId = p.postId
		    AND (rg.region IN :regions OR rg.region = com.example.packhub.domain.filter.entity.Region.NATIONWIDE)))
		  AND (:allConditions = TRUE OR EXISTS (
		    SELECT 1 FROM PostTradeCondition tc WHERE tc.postId = p.postId AND tc.tradeCondition IN :conditions))
		ORDER BY
		  CASE WHEN :sort = 'PRICE_ASC' THEN pt.price END ASC,
		  CASE WHEN :sort = 'PRICE_DESC' THEN pt.price END DESC,
		  p.createdAt DESC, p.postId DESC
		""",
		countQuery = """
		SELECT COUNT(p)
		FROM Post p
		WHERE p.postType = :postType
		  AND p.status IN (com.example.packhub.domain.post.entity.PostStatus.OPEN,
		                   com.example.packhub.domain.post.entity.PostStatus.CLOSED)
		  AND p.visibility = com.example.packhub.domain.post.entity.PostVisibility.VISIBLE
		  AND p.deletedAt IS NULL
		  AND (:keyword IS NULL OR p.title LIKE :keyword ESCAPE '!')
		  AND (:allCategories = TRUE OR EXISTS (
		    SELECT 1 FROM PostCategory pc WHERE pc.postId = p.postId AND pc.categoryId IN :categoryIds))
		  AND (:allRegions = TRUE OR EXISTS (
		    SELECT 1 FROM PostRegion rg WHERE rg.postId = p.postId
		    AND (rg.region IN :regions OR rg.region = com.example.packhub.domain.filter.entity.Region.NATIONWIDE)))
		  AND (:allConditions = TRUE OR EXISTS (
		    SELECT 1 FROM PostTradeCondition tc WHERE tc.postId = p.postId AND tc.tradeCondition IN :conditions))
		""")
	Page<TradeSummaryResponse> searchTrades(@Param("postType") PostType postType, @Param("keyword") String keyword,
		@Param("allCategories") boolean allCategories, @Param("categoryIds") Collection<Long> categoryIds,
		@Param("allRegions") boolean allRegions, @Param("regions") Collection<Region> regions,
		@Param("allConditions") boolean allConditions, @Param("conditions") Collection<TradeCondition> conditions,
		@Param("sort") String sort, Pageable pageable);

	/**
	 * 구인구직 목록 카드 (6-1-a·6-1-b). 의뢰·외주와 같게 게시 중(OPEN)인 글만 보여 준다.
	 * 구직 글은 업체가 없어서 Company를 LEFT JOIN으로 잇고, 검색어는 제목이나 업체명에서 찾는다. 정렬은 최신순이다.
	 *
	 * @param postType   JOB_OFFER(구인 글) 또는 JOB_SEEK(구직 글)
	 * @param conditions 글이 고른 추가조건 중 하나라도 이 안에 있어야 한다
	 */
	@Query(value = """
		SELECT new com.example.packhub.domain.post.dto.JobSummaryResponse(
		       p.postId, p.title, p.status, c.companyId, c.name, pj.jobRole, pj.employmentType, pj.workRegion,
		       pj.careerText, pj.startDateText, p.createdAt)
		FROM Post p
		JOIN PostJob pj ON pj.postId = p.postId
		LEFT JOIN Company c ON c.companyId = p.companyId
		WHERE p.postType = :postType
		  AND p.status = com.example.packhub.domain.post.entity.PostStatus.OPEN
		  AND p.visibility = com.example.packhub.domain.post.entity.PostVisibility.VISIBLE
		  AND p.deletedAt IS NULL
		  AND (:keyword IS NULL OR p.title LIKE :keyword ESCAPE '!' OR c.name LIKE :keyword ESCAPE '!')
		  AND (:allCategories = TRUE OR EXISTS (
		    SELECT 1 FROM PostCategory pc WHERE pc.postId = p.postId AND pc.categoryId IN :categoryIds))
		  AND (:allRegions = TRUE OR EXISTS (
		    SELECT 1 FROM PostRegion rg WHERE rg.postId = p.postId
		    AND (rg.region IN :regions OR rg.region = com.example.packhub.domain.filter.entity.Region.NATIONWIDE)))
		  AND (:allConditions = TRUE OR EXISTS (
		    SELECT 1 FROM PostJobCondition jc WHERE jc.postId = p.postId AND jc.jobCondition IN :conditions))
		ORDER BY p.createdAt DESC, p.postId DESC
		""",
		countQuery = """
		SELECT COUNT(p)
		FROM Post p
		LEFT JOIN Company c ON c.companyId = p.companyId
		WHERE p.postType = :postType
		  AND p.status = com.example.packhub.domain.post.entity.PostStatus.OPEN
		  AND p.visibility = com.example.packhub.domain.post.entity.PostVisibility.VISIBLE
		  AND p.deletedAt IS NULL
		  AND (:keyword IS NULL OR p.title LIKE :keyword ESCAPE '!' OR c.name LIKE :keyword ESCAPE '!')
		  AND (:allCategories = TRUE OR EXISTS (
		    SELECT 1 FROM PostCategory pc WHERE pc.postId = p.postId AND pc.categoryId IN :categoryIds))
		  AND (:allRegions = TRUE OR EXISTS (
		    SELECT 1 FROM PostRegion rg WHERE rg.postId = p.postId
		    AND (rg.region IN :regions OR rg.region = com.example.packhub.domain.filter.entity.Region.NATIONWIDE)))
		  AND (:allConditions = TRUE OR EXISTS (
		    SELECT 1 FROM PostJobCondition jc WHERE jc.postId = p.postId AND jc.jobCondition IN :conditions))
		""")
	Page<JobSummaryResponse> searchJobs(@Param("postType") PostType postType, @Param("keyword") String keyword,
		@Param("allCategories") boolean allCategories, @Param("categoryIds") Collection<Long> categoryIds,
		@Param("allRegions") boolean allRegions, @Param("regions") Collection<Region> regions,
		@Param("allConditions") boolean allConditions, @Param("conditions") Collection<JobCondition> conditions,
		Pageable pageable);
}
