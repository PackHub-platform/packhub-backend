package com.example.packhub.domain.chat.repository;

import com.example.packhub.domain.chat.entity.ChatParticipant;
import com.example.packhub.domain.company.entity.Company;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatParticipantRepository extends JpaRepository<ChatParticipant, Long> {

	Optional<ChatParticipant> findByChatRoomIdAndMemberIdAndLeftAtIsNull(Long chatRoomId, Long memberId);

	boolean existsByChatRoomIdAndMemberIdAndLeftAtIsNull(Long chatRoomId, Long memberId);

	/** 다시 들어가기: 내가 나갔던 방 */
	Optional<ChatParticipant> findByChatRoomIdAndMemberIdAndLeftAtIsNotNull(Long chatRoomId, Long memberId);

	List<ChatParticipant> findByChatRoomId(Long chatRoomId);

	/** 신고 확인용: 지금 참여 중인지와 상관없이 이 방에 참여했던 기록 (나갔거나 탈퇴한 신고자 포함) */
	boolean existsByChatRoomIdAndMemberId(Long chatRoomId, Long memberId);

	/** 회원 탈퇴: 이 회원이 아직 참여 중인 방들 */
	List<ChatParticipant> findByMemberIdAndLeftAtIsNull(Long memberId);

	List<ChatParticipant> findByChatRoomIdIn(Collection<Long> chatRoomIds);

	/**
	 * 안 읽은 메시지가 하나라도 있는 내 방의 수. 떠난 방은 빼고, 안 읽은 메시지의 기준은
	 * ChatMessageRepository.countUnread와 같다 (내가 보낸 것과 안내 메시지는 세지 않음). 한쪽을 바꾸면 같이 바꾼다.
	 */
	@Query("""
		SELECT COUNT(p) FROM ChatParticipant p
		WHERE p.memberId = :memberId AND p.leftAt IS NULL
		  AND EXISTS (SELECT 1 FROM ChatMessage m
		    WHERE m.chatRoomId = p.chatRoomId
		      AND (p.lastReadMessageId IS NULL OR m.chatMessageId > p.lastReadMessageId)
		      AND m.senderId IS NOT NULL AND m.senderId <> :memberId)
		""")
	long countUnreadRooms(@Param("memberId") Long memberId);

	/**
	 * 읽음 위치를 이 번호로 옮긴다. 이미 더 뒤까지 읽었으면 바꾸지 않는다.
	 * DB에서 바로 비교·저장해서, 늦게 끝난 요청이 읽음 위치를 되돌리지 못한다.
	 * 엔티티를 고쳐 저장하지 않으므로 같은 행의 설정(내 정보 공개 등)을 예전 값으로 덮어쓰지도 않는다.
	 */
	@Modifying(flushAutomatically = true)
	@Query("""
		UPDATE ChatParticipant p SET p.lastReadMessageId = :chatMessageId
		WHERE p.chatParticipantId = :chatParticipantId
		  AND (p.lastReadMessageId IS NULL OR p.lastReadMessageId < :chatMessageId)
		""")
	int readUpTo(@Param("chatParticipantId") Long chatParticipantId, @Param("chatMessageId") Long chatMessageId);

	/** 상대 이름 대신 보여 줄 업체. 업체 표는 대철 담당이라 읽기만 한다 */
	@Query("SELECT c FROM Company c WHERE c.memberId IN :memberIds AND c.deletedAt IS NULL")
	List<Company> findCompaniesOf(@Param("memberIds") Collection<Long> memberIds);
}
