package com.example.packhub.domain.subscription.repository;

import com.example.packhub.domain.subscription.entity.Payment;
import com.example.packhub.domain.subscription.entity.PaymentStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

	/** 오늘 마지막 주문번호를 찾는다 (prefix 예: "PH-20261119-"). */
	Optional<Payment> findTopByOrderNoStartingWithOrderByOrderNoDesc(String prefix);

	/** 같은 주문이 동시에 두 번 승인되지 않도록 행을 잠그고 조회한다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Payment> findForUpdateByOrderNo(String orderNo);

	List<Payment> findTop5ByMemberIdAndStatusOrderByPaymentIdDesc(Long memberId, PaymentStatus status);

	/** 관리자 기업회원 팝업(15-3)의 최근 결제 5건. 결제 대기(PENDING)는 뺀다 */
	List<Payment> findTop5ByMemberIdAndStatusNotOrderByPaymentIdDesc(Long memberId, PaymentStatus status);

	@Query("select p.memberId from Payment p where p.orderNo = :orderNo")
	Optional<Long> findMemberIdByOrderNo(@Param("orderNo") String orderNo);

	/** 결제 내역 (11-9). 결제 대기(PENDING) 주문은 빼고 최근 순 */
	Page<Payment> findByMemberIdAndStatusNotOrderByPaymentIdDesc(Long memberId, PaymentStatus status,
		Pageable pageable);

	Optional<Payment> findByOrderNoAndMemberId(String orderNo, Long memberId);

	boolean existsByOrderNoAndMemberIdAndStatus(String orderNo, Long memberId, PaymentStatus status);

	boolean existsByMemberIdAndStatus(Long memberId, PaymentStatus status);

	/** 이 이용권의 정기결제 주문이 since 뒤에 있는지 (같은 날 두 번 결제하지 않게) */
	boolean existsBySubscriptionIdAndCreatedAtGreaterThanEqual(Long subscriptionId, LocalDateTime since);

	/** 이 이용권의 정기결제 중 since 뒤에 실패한 횟수 (결제일부터 세면 재시도 횟수가 된다) */
	long countBySubscriptionIdAndStatusAndCreatedAtGreaterThanEqual(Long subscriptionId, PaymentStatus status,
		LocalDateTime since);

	/** 결과를 다시 확인할 주문 (UNCONFIRMED) */
	@Query("select p.orderNo from Payment p where p.status = :status order by p.paymentId")
	List<String> findOrderNosByStatus(@Param("status") PaymentStatus status);
}
