package com.example.packhub.domain.chat.repository;

import com.example.packhub.domain.chat.entity.ChatMessage;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

	/** 새 메시지 폴링: after보다 뒤에 온 메시지, 오래된 것부터 */
	List<ChatMessage> findByChatRoomIdAndChatMessageIdGreaterThanOrderByChatMessageIdAsc(Long chatRoomId,
		Long after, Pageable pageable);

	/** 위로 스크롤: before보다 앞 메시지, 최근 것부터 (서비스에서 다시 뒤집는다) */
	List<ChatMessage> findByChatRoomIdAndChatMessageIdLessThanOrderByChatMessageIdDesc(Long chatRoomId,
		Long before, Pageable pageable);

	/** 방에 처음 들어왔을 때: 최근 메시지, 최근 것부터 (서비스에서 다시 뒤집는다) */
	List<ChatMessage> findByChatRoomIdOrderByChatMessageIdDesc(Long chatRoomId, Pageable pageable);

	/**
	 * 방마다 내가 안 읽은 메시지 수. 내가 보낸 메시지와 안내(SYSTEM) 메시지는 세지 않는다.
	 * 결과 한 줄은 [chatRoomId, count]이고, 안 읽은 게 없는 방은 줄이 없다.
	 */
	@Query("""
		SELECT p.chatRoomId, COUNT(m) FROM ChatParticipant p, ChatMessage m
		WHERE m.chatRoomId = p.chatRoomId
		  AND p.memberId = :memberId AND p.chatRoomId IN :chatRoomIds
		  AND (p.lastReadMessageId IS NULL OR m.chatMessageId > p.lastReadMessageId)
		  AND m.senderId IS NOT NULL AND m.senderId <> :memberId
		GROUP BY p.chatRoomId
		""")
	List<Object[]> countUnread(@Param("memberId") Long memberId, @Param("chatRoomIds") Collection<Long> chatRoomIds);
}
