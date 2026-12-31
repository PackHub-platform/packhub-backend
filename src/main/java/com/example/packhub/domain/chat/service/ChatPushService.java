package com.example.packhub.domain.chat.service;

import com.example.packhub.domain.chat.dto.ChatEventResponse;
import com.example.packhub.domain.chat.dto.ChatFileResponse;
import com.example.packhub.domain.chat.dto.ChatMessageResponse;
import com.example.packhub.domain.chat.entity.ChatMessage;
import com.example.packhub.domain.chat.entity.ChatParticipant;
import com.example.packhub.domain.chat.repository.ChatParticipantRepository;
import com.example.packhub.global.websocket.StompDestinations;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 채팅 알림을 참여 중인 회원에게 웹소켓으로 보낸다. 나간 회원에게는 보내지 않는다.
 * 저장하는 트랜잭션 안에서 부르면, 커밋된 뒤에 보낸다. 저장이 취소되면 보내지 않는다.
 * 연결이 없는 회원에게는 아무 일도 일어나지 않는다. 메시지는 DB에 있으므로 다시 연결한 뒤 목록 API(after)로 받는다.
 */
@Service
@RequiredArgsConstructor
public class ChatPushService {

	private final ChatParticipantRepository chatParticipantRepository;
	private final ApplicationEventPublisher eventPublisher;
	private final SimpMessagingTemplate messagingTemplate;

	/** 새 메시지를 보낸 사람(다른 탭·기기)과 상대 모두에게 알린다. 파일이 없으면 file은 null */
	@Transactional(propagation = Propagation.MANDATORY)
	public void pushMessage(ChatMessage message, ChatFileResponse file) {
		for (Long memberId : activeMemberIds(message.getChatRoomId())) {
			eventPublisher.publishEvent(new ChatPush(memberId,
				ChatEventResponse.message(ChatMessageResponse.of(message, memberId, file))));
		}
	}

	/** readerId가 lastReadMessageId까지 읽었다고 상대에게 알린다 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void pushRead(Long chatRoomId, Long readerId, Long lastReadMessageId) {
		for (Long memberId : activeMemberIds(chatRoomId)) {
			if (!memberId.equals(readerId)) {
				eventPublisher.publishEvent(new ChatPush(memberId, ChatEventResponse.read(chatRoomId, lastReadMessageId)));
			}
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void send(ChatPush push) {
		messagingTemplate.convertAndSendToUser(String.valueOf(push.memberId()), StompDestinations.CHAT_QUEUE,
			push.event());
	}

	private List<Long> activeMemberIds(Long chatRoomId) {
		return chatParticipantRepository.findByChatRoomId(chatRoomId).stream()
			.filter(participant -> !participant.hasLeft())
			.map(ChatParticipant::getMemberId)
			.toList();
	}

	/** 회원 한 명에게 보낼 알림. 커밋될 때까지 기다린다 */
	public record ChatPush(Long memberId, ChatEventResponse event) {
	}
}
