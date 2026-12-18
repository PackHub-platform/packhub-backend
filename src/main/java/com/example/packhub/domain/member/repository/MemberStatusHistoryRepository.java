package com.example.packhub.domain.member.repository;

import com.example.packhub.domain.member.entity.MemberStatusHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberStatusHistoryRepository extends JpaRepository<MemberStatusHistory, Long> {

	/** 최근 것부터 */
	List<MemberStatusHistory> findByMemberIdOrderByMemberStatusHistoryIdDesc(Long memberId);
}
