package com.example.packhub.domain.subscription.repository;

import com.example.packhub.domain.subscription.entity.Subscription;
import com.example.packhub.domain.subscription.entity.SubscriptionStatus;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

	/** 날짜와 관계없이 이용 중으로 보는 상태. 결제일이 지나면 정기결제 스케줄러가 결제하거나 만료한다 */
	List<SubscriptionStatus> RENEWING = List.of(SubscriptionStatus.ACTIVE, SubscriptionStatus.PAYMENT_FAILED);

	/**
	 * 이용 중인 이용권: ACTIVE·PAYMENT_FAILED(정기결제 재시도 중)는 날짜와 관계없이, CANCEL_SCHEDULED는 종료일 당일까지.
	 * ACTIVE를 날짜로 끊지 않는 이유: 결제일 0시부터 스케줄러가 결제하기 전까지 이용이 끊기지 않게 하기 위해서다.
	 */
	default Optional<Subscription> findInUse(Long memberId, LocalDate today) {
		return findInUse(memberId, RENEWING, SubscriptionStatus.CANCEL_SCHEDULED, today).stream().findFirst();
	}

	@Query("""
		select s from Subscription s
		where s.memberId = :memberId
		  and (s.status in :renewing or (s.status = :cancelScheduled and s.currentPeriodEnd >= :today))
		order by s.subscriptionId desc""")
	List<Subscription> findInUse(@Param("memberId") Long memberId,
		@Param("renewing") Collection<SubscriptionStatus> renewing,
		@Param("cancelScheduled") SubscriptionStatus cancelScheduled, @Param("today") LocalDate today);

	/** 여러 회원의 이용 중 이용권 (관리자 회원 목록). 기준은 findInUse와 같고, 회원마다 최근 것이 앞에 온다 */
	default List<Subscription> findInUseByMemberIds(Collection<Long> memberIds, LocalDate today) {
		return findInUseByMemberIds(memberIds, RENEWING, SubscriptionStatus.CANCEL_SCHEDULED, today);
	}

	@Query("""
		select s from Subscription s
		where s.memberId in :memberIds
		  and (s.status in :renewing or (s.status = :cancelScheduled and s.currentPeriodEnd >= :today))
		order by s.subscriptionId desc""")
	List<Subscription> findInUseByMemberIds(@Param("memberIds") Collection<Long> memberIds,
		@Param("renewing") Collection<SubscriptionStatus> renewing,
		@Param("cancelScheduled") SubscriptionStatus cancelScheduled, @Param("today") LocalDate today);

	@Query("select s.memberId from Subscription s where s.subscriptionId = :subscriptionId")
	Optional<Long> findMemberIdBySubscriptionId(@Param("subscriptionId") Long subscriptionId);

	/** 정기결제할 이용권: 자동결제가 켜져 있고 결제일이 오늘이거나 지났다 */
	@Query("""
		select s.subscriptionId from Subscription s
		where s.status in :statuses and s.autoRenew = true and s.nextBillingDate <= :today
		order by s.subscriptionId""")
	List<Long> findIdsDueForRenewal(@Param("statuses") Collection<SubscriptionStatus> statuses,
		@Param("today") LocalDate today);

	/** 이 상태이면서 이용기간이 끝난(종료일이 today 전인) 이용권 */
	@Query("""
		select s.subscriptionId from Subscription s
		where s.status = :status and s.currentPeriodEnd < :today
		order by s.subscriptionId""")
	List<Long> findIdsEndedWithStatus(@Param("status") SubscriptionStatus status, @Param("today") LocalDate today);
}
