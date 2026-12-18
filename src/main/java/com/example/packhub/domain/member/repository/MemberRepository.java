package com.example.packhub.domain.member.repository;

import com.example.packhub.domain.member.entity.Member;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.jpa.repository.Lock;

public interface MemberRepository extends JpaRepository<Member, Long> {

	Optional<Member> findByEmail(String email);

	/** 아이디 찾기(2-2): 가입한 휴대폰 번호로 찾는다. 번호는 회원마다 하나다(UNIQUE) */
	Optional<Member> findByPhone(String phone);

	/** customerKey가 아직 없을 때만 넣는다. 동시에 두 번 불려도 먼저 들어간 값이 남는다 */
	@Transactional
	@Modifying(clearAutomatically = true)
	@Query("update Member m set m.customerKey = :customerKey where m.memberId = :memberId and m.customerKey is null")
	int assignCustomerKey(@Param("memberId") Long memberId, @Param("customerKey") String customerKey);

	@Query("select m.customerKey from Member m where m.memberId = :memberId")
	Optional<String> findCustomerKey(@Param("memberId") Long memberId);

	boolean existsByEmail(String email);

	boolean existsByPhone(String phone);

	/** 관리자가 상태를 바꿀 때. 두 관리자가 동시에 바꿔도 차례대로 처리되도록 행을 잠그고 조회한다 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Member> findForUpdateByMemberId(Long memberId);
}
