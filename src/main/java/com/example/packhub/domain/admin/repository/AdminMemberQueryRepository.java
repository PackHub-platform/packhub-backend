package com.example.packhub.domain.admin.repository;

import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberStatus;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.entity.Role;
import com.example.packhub.domain.subscription.entity.SubscriptionStatus;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 관리자 회원 관리(15-1~15-3) 조회 전용. 회원·업체·이용권 테이블을 읽기만 한다.
 * 회원 상태를 바꾸는 일은 MemberModerationService(승완)를 부른다.
 */
public interface AdminMemberQueryRepository extends Repository<Member, Long> {

	/**
	 * 관리자 회원 목록. 관리자 계정은 빼고 가입 최신 순이다. 업체명은 삭제되지 않은 업체만 붙인다.
	 *
	 * @param memberType       회원 유형. null이면 전체
	 * @param status           계정 상태. null이면 전체
	 * @param excludeWithdrawn true면 탈퇴한 회원을 뺀다
	 * @param keyword          이름·업체명에 쓸 LIKE 패턴('!'로 이스케이프). null이면 검색어 조건 없음
	 */
	@Query(value = """
		SELECT new com.example.packhub.domain.admin.repository.AdminMemberRow(
		  m.memberId, m.memberType, m.name, c.name, m.status)
		FROM Member m
		LEFT JOIN Company c ON c.memberId = m.memberId AND c.deletedAt IS NULL
		WHERE m.role = :role
		  AND (:memberType IS NULL OR m.memberType = :memberType)
		  AND (:status IS NULL OR m.status = :status)
		  AND (:excludeWithdrawn = FALSE OR m.status <> :withdrawn)
		  AND (:keyword IS NULL OR m.name LIKE :keyword ESCAPE '!' OR c.name LIKE :keyword ESCAPE '!')
		ORDER BY m.memberId DESC
		""",
		countQuery = """
			SELECT COUNT(m)
			FROM Member m
			LEFT JOIN Company c ON c.memberId = m.memberId AND c.deletedAt IS NULL
			WHERE m.role = :role
			  AND (:memberType IS NULL OR m.memberType = :memberType)
			  AND (:status IS NULL OR m.status = :status)
			  AND (:excludeWithdrawn = FALSE OR m.status <> :withdrawn)
			  AND (:keyword IS NULL OR m.name LIKE :keyword ESCAPE '!' OR c.name LIKE :keyword ESCAPE '!')
			""")
	Page<AdminMemberRow> search(@Param("role") Role role, @Param("memberType") MemberType memberType,
		@Param("status") MemberStatus status, @Param("excludeWithdrawn") boolean excludeWithdrawn,
		@Param("withdrawn") MemberStatus withdrawn, @Param("keyword") String keyword, Pageable pageable);

	/** 회원 유형별 인원 [memberType, count]. 이 권한이면서 탈퇴하지 않은 회원만 센다 */
	@Query("""
		SELECT m.memberType, COUNT(m) FROM Member m
		WHERE m.role = :role AND m.status <> :withdrawn
		GROUP BY m.memberType
		""")
	List<Object[]> countByMemberType(@Param("role") Role role, @Param("withdrawn") MemberStatus withdrawn);

	/**
	 * 탈퇴하지 않은 기업회원의 이용 중 이용권을 플랜별로 센다 [planId, count].
	 * 이용 중 기준은 SubscriptionRepository.findInUse와 같다.
	 */
	@Query("""
		SELECT s.planId, COUNT(DISTINCT s.memberId)
		FROM Subscription s, Member m
		WHERE m.memberId = s.memberId
		  AND m.role = :role AND m.memberType = :memberType AND m.status <> :withdrawn
		  AND (s.status IN :renewing OR (s.status = :cancelScheduled AND s.currentPeriodEnd >= :today))
		GROUP BY s.planId
		""")
	List<Object[]> countInUseByPlan(@Param("role") Role role, @Param("memberType") MemberType memberType,
		@Param("withdrawn") MemberStatus withdrawn, @Param("renewing") Collection<SubscriptionStatus> renewing,
		@Param("cancelScheduled") SubscriptionStatus cancelScheduled, @Param("today") LocalDate today);
}
