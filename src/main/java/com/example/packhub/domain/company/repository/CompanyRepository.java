package com.example.packhub.domain.company.repository;

import com.example.packhub.domain.company.entity.CertificationType;
import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.company.entity.CompanyVisibility;
import com.example.packhub.domain.filter.entity.ProductionCondition;
import com.example.packhub.domain.filter.entity.Region;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CompanyRepository extends JpaRepository<Company, Long> {

	/** 삭제하지 않은 업체가 이미 있는지 (기업회원당 1개) */
	boolean existsByMemberIdAndDeletedAtIsNull(Long memberId);

	/** 수정용. 같은 업체의 수정이 동시에 와도 차례대로 처리되도록 업체 행을 잠그고 조회한다 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Company> findForUpdateByMemberIdAndDeletedAtIsNull(Long memberId);

	/** 삭제하지 않았고 노출 상태가 맞는 업체가 있는지 */
	boolean existsByCompanyIdAndVisibilityAndDeletedAtIsNull(Long companyId, CompanyVisibility visibility);

	/** 회원이 등록한 업체 (삭제한 업체 제외). 노출 상태와 상관없이 찾는다 */
	Optional<Company> findByMemberIdAndDeletedAtIsNull(Long memberId);

	/** 삭제하지 않았고 노출 상태가 맞는 업체만 찾는다 */
	Optional<Company> findByCompanyIdAndVisibilityAndDeletedAtIsNull(Long companyId, CompanyVisibility visibility);

	/**
	 * 업체 목록. 삭제하지 않았고 노출 상태가 맞는 업체 중에서 찾는다.
	 *
	 * @param keyword       업체명·업종·생산품목에 쓸 LIKE 패턴('!'로 이스케이프). null이면 검색어 조건 없음
	 * @param allCategories true면 카테고리 조건 없음
	 * @param categoryIds   업체의 카테고리(소분류) 중 하나라도 이 안에 있어야 한다
	 * @param allCertTypes  true면 인증 조건 없음
	 * @param certTypes     업체의 보유 인증 중 하나라도 이 안에 있어야 한다
	 * @param allRegions    true면 지역 조건 없음
	 * @param regions       업체의 지역 중 하나라도 이 안에 있으면 찾는다. 업체가 전국(NATIONWIDE)을 골랐으면 어느 지역으로 찾아도 나온다
	 * @param allConditions true면 제작·거래 조건 없음
	 * @param conditions    업체의 제작·거래 조건 중 하나라도 이 안에 있어야 한다
	 */
	@Query("""
		SELECT c FROM Company c
		WHERE c.deletedAt IS NULL AND c.visibility = :visibility
		  AND (:keyword IS NULL OR c.name LIKE :keyword ESCAPE '!'
		       OR c.industry LIKE :keyword ESCAPE '!' OR c.products LIKE :keyword ESCAPE '!')
		  AND (:allCategories = TRUE OR EXISTS (
		       SELECT 1 FROM CompanyCategory cc
		       WHERE cc.companyId = c.companyId AND cc.categoryId IN :categoryIds))
		  AND (:allCertTypes = TRUE OR EXISTS (
		       SELECT 1 FROM CompanyCertification ct
		       WHERE ct.companyId = c.companyId AND ct.certType IN :certTypes))
		  AND (:allRegions = TRUE OR EXISTS (
		       SELECT 1 FROM CompanyRegion rg
		       WHERE rg.companyId = c.companyId
		       AND (rg.region IN :regions OR rg.region = com.example.packhub.domain.filter.entity.Region.NATIONWIDE)))
		  AND (:allConditions = TRUE OR EXISTS (
		       SELECT 1 FROM CompanyProductionCondition pc
		       WHERE pc.companyId = c.companyId AND pc.productionCondition IN :conditions))
		""")
	Page<Company> search(@Param("visibility") CompanyVisibility visibility, @Param("keyword") String keyword,
		@Param("allCategories") boolean allCategories, @Param("categoryIds") Collection<Long> categoryIds,
		@Param("allCertTypes") boolean allCertTypes, @Param("certTypes") Collection<CertificationType> certTypes,
		@Param("allRegions") boolean allRegions, @Param("regions") Collection<Region> regions,
		@Param("allConditions") boolean allConditions, @Param("conditions") Collection<ProductionCondition> conditions,
		Pageable pageable);
}
