package com.example.packhub.domain.report.repository;

import com.example.packhub.domain.report.entity.Report;
import com.example.packhub.domain.report.entity.ReportStatus;
import com.example.packhub.domain.report.entity.ReportTargetType;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportRepository extends JpaRepository<Report, Long> {

	/**
	 * 신고 목록. 정렬은 Pageable로 받는다.
	 *
	 * @param status     처리 상태. null이면 전체
	 * @param targetType 대상 종류. null이면 전체
	 */
	@Query("""
		SELECT r FROM Report r
		WHERE (:status IS NULL OR r.status = :status)
		  AND (:targetType IS NULL OR r.targetType = :targetType)
		""")
	Page<Report> search(@Param("status") ReportStatus status, @Param("targetType") ReportTargetType targetType,
		Pageable pageable);

	/** 같은 사람이 같은 대상을 신고했고 아직 처리 대기 중인지 */
	boolean existsByReporterIdAndTargetTypeAndTargetIdAndStatus(Long reporterId, ReportTargetType targetType,
		Long targetId, ReportStatus status);

	/** 처리할 때 잠근다. 두 관리자가 동시에 처리해 조치가 두 번 들어가지 않게 한다 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT r FROM Report r WHERE r.reportId = :reportId")
	Optional<Report> findForUpdate(@Param("reportId") Long reportId);
}
