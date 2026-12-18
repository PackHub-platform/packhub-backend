package com.example.packhub.domain.member.repository;

import com.example.packhub.domain.member.entity.MemberProfile;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberProfileRepository extends JpaRepository<MemberProfile, Long> {

	/**
	 * 프로필 행이 없으면 빈 행을 만든다. 이미 있으면 아무것도 하지 않는다(INSERT IGNORE).
	 * 첫 저장을 동시에 두 번 보내도(더블 클릭) PK 중복으로 실패하지 않는다. 나머지 칸은 DB 기본값(비어 있음·비공개)이다.
	 */
	@Modifying
	@Query(value = "INSERT IGNORE INTO MemberProfile (memberId) VALUES (:memberId)", nativeQuery = true)
	void insertIfAbsent(@Param("memberId") Long memberId);

	/** 저장할 때 행을 잠근다. 동시에 두 번 저장하면 차례대로 처리되어 둘 중 나중 값이 남는다 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<MemberProfile> findForUpdateByMemberId(Long memberId);
}
