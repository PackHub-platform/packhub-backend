package com.example.packhub.domain.member.repository;

import com.example.packhub.domain.member.entity.Member;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface MemberRepository extends JpaRepository<Member, Long> {

	Optional<Member> findByEmail(String email);

	boolean existsByEmail(String email);

	boolean existsByPhone(String phone);

	/** 관리자가 상태를 바꿀 때. 두 관리자가 동시에 바꿔도 차례대로 처리되도록 행을 잠그고 조회한다 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Member> findForUpdateByMemberId(Long memberId);
}
