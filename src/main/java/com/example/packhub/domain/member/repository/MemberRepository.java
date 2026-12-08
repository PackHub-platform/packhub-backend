package com.example.packhub.domain.member.repository;

import com.example.packhub.domain.member.entity.Member;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface MemberRepository extends JpaRepository<Member, Long> {

	Optional<Member> findByEmail(String email);

	/** customerKey가 아직 없을 때만 넣는다. 동시에 두 번 불려도 먼저 들어간 값이 남는다 */
	@Transactional
	@Modifying(clearAutomatically = true)
	@Query("update Member m set m.customerKey = :customerKey where m.memberId = :memberId and m.customerKey is null")
	int assignCustomerKey(@Param("memberId") Long memberId, @Param("customerKey") String customerKey);

	@Query("select m.customerKey from Member m where m.memberId = :memberId")
	Optional<String> findCustomerKey(@Param("memberId") Long memberId);

	boolean existsByEmail(String email);

	boolean existsByPhone(String phone);
}
