package com.example.packhub.domain.subscription.repository;

import com.example.packhub.domain.subscription.entity.PaymentMethod;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentMethodRepository extends JpaRepository<PaymentMethod, Long> {

	/** 회원의 지우지 않은 카드 (회원 탈퇴 때 모두 지운다) */
	List<PaymentMethod> findByMemberIdAndDeletedAtIsNull(Long memberId);
}
