package com.example.packhub.domain.chat.repository;

import com.example.packhub.domain.chat.entity.ChatContextType;
import com.example.packhub.domain.chat.entity.ChatRoom;
import com.example.packhub.domain.post.entity.PostType;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

	Optional<ChatRoom> findByPostIdAndInquirerId(Long postId, Long inquirerId);

	Optional<ChatRoom> findByCompanyIdAndInquirerId(Long companyId, Long inquirerId);

	/**
	 * 메시지를 보낼 때 방을 잠근다. 같은 방의 메시지는 번호를 받은 순서대로 저장(커밋)되어,
	 * 폴링(after)이 아직 저장되지 않은 앞 번호를 건너뛰지 않는다.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT r FROM ChatRoom r WHERE r.chatRoomId = :chatRoomId")
	Optional<ChatRoom> findForUpdate(@Param("chatRoomId") Long chatRoomId);

	/**
	 * 내가 참여한 채팅방, 마지막 메시지가 최근인 방부터.
	 * lastMessageAt은 초 단위라 같은 초에 온 메시지끼리 순서를 못 가린다. 그래서 정렬은 방의 마지막 메시지 번호로 한다.
	 * 검색어는 게시글 제목, 상대 이름, 상대 업체명에서 찾는다 (keyword는 %...% 형태, null이면 전체).
	 * contextType이 null이면 모든 서비스, 아니면 그 서비스의 방만 찾는다. postTypes는 게시글 방일 때만 본다 (ChatServiceFilter).
	 * 삭제된 글에서 시작한 방도 그 글의 종류로 거른다 (목록 응답의 postType과 같게).
	 */
	@Query(value = """
		SELECT r FROM ChatRoom r
		WHERE EXISTS (SELECT 1 FROM ChatParticipant me
		    WHERE me.chatRoomId = r.chatRoomId AND me.memberId = :memberId AND me.leftAt IS NULL)
		  AND (:contextType IS NULL OR (r.contextType = :contextType
		    AND (r.postId IS NULL OR EXISTS (SELECT 1 FROM Post sp
		        WHERE sp.postId = r.postId AND sp.postType IN :postTypes))))
		  AND (:keyword IS NULL
		    OR EXISTS (SELECT 1 FROM Post p WHERE p.postId = r.postId AND p.title LIKE :keyword ESCAPE '!')
		    OR EXISTS (SELECT 1 FROM ChatParticipant op, Member m
		        WHERE op.chatRoomId = r.chatRoomId AND op.memberId <> :memberId
		        AND m.memberId = op.memberId AND m.name LIKE :keyword ESCAPE '!')
		    OR EXISTS (SELECT 1 FROM ChatParticipant op2, Company c
		        WHERE op2.chatRoomId = r.chatRoomId AND op2.memberId <> :memberId
		        AND c.memberId = op2.memberId AND c.deletedAt IS NULL AND c.name LIKE :keyword ESCAPE '!'))
		ORDER BY (SELECT MAX(lm.chatMessageId) FROM ChatMessage lm WHERE lm.chatRoomId = r.chatRoomId) DESC,
		  r.chatRoomId DESC
		""", countQuery = """
		SELECT COUNT(r) FROM ChatRoom r
		WHERE EXISTS (SELECT 1 FROM ChatParticipant me
		    WHERE me.chatRoomId = r.chatRoomId AND me.memberId = :memberId AND me.leftAt IS NULL)
		  AND (:contextType IS NULL OR (r.contextType = :contextType
		    AND (r.postId IS NULL OR EXISTS (SELECT 1 FROM Post sp
		        WHERE sp.postId = r.postId AND sp.postType IN :postTypes))))
		  AND (:keyword IS NULL
		    OR EXISTS (SELECT 1 FROM Post p WHERE p.postId = r.postId AND p.title LIKE :keyword ESCAPE '!')
		    OR EXISTS (SELECT 1 FROM ChatParticipant op, Member m
		        WHERE op.chatRoomId = r.chatRoomId AND op.memberId <> :memberId
		        AND m.memberId = op.memberId AND m.name LIKE :keyword ESCAPE '!')
		    OR EXISTS (SELECT 1 FROM ChatParticipant op2, Company c
		        WHERE op2.chatRoomId = r.chatRoomId AND op2.memberId <> :memberId
		        AND c.memberId = op2.memberId AND c.deletedAt IS NULL AND c.name LIKE :keyword ESCAPE '!'))
		""")
	Page<ChatRoom> findMyRooms(@Param("memberId") Long memberId, @Param("keyword") String keyword,
		@Param("contextType") ChatContextType contextType, @Param("postTypes") Collection<PostType> postTypes,
		Pageable pageable);
}
