package com.example.packhub.domain.chat.repository;

import com.example.packhub.domain.chat.entity.ChatParticipant;
import com.example.packhub.domain.company.entity.Company;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatParticipantRepository extends JpaRepository<ChatParticipant, Long> {

	Optional<ChatParticipant> findByChatRoomIdAndMemberIdAndLeftAtIsNull(Long chatRoomId, Long memberId);

	List<ChatParticipant> findByChatRoomId(Long chatRoomId);

	List<ChatParticipant> findByChatRoomIdIn(Collection<Long> chatRoomIds);

	/** 상대 이름 대신 보여 줄 업체. 업체 표는 대철 담당이라 읽기만 한다 */
	@Query("SELECT c FROM Company c WHERE c.memberId IN :memberIds AND c.deletedAt IS NULL")
	List<Company> findCompaniesOf(@Param("memberIds") Collection<Long> memberIds);
}
