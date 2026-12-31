package com.example.packhub.domain.chat.service;

import com.example.packhub.domain.chat.dto.ChatFileResponse;
import com.example.packhub.domain.chat.dto.ChatMessageListResponse;
import com.example.packhub.domain.chat.dto.ChatMessageResponse;
import com.example.packhub.domain.chat.dto.ChatMessageSendRequest;
import com.example.packhub.domain.chat.entity.ChatMessage;
import com.example.packhub.domain.chat.entity.ChatParticipant;
import com.example.packhub.domain.chat.entity.ChatRoom;
import com.example.packhub.domain.chat.repository.ChatMessageRepository;
import com.example.packhub.domain.chat.repository.ChatParticipantRepository;
import com.example.packhub.domain.file.entity.File;
import com.example.packhub.domain.file.entity.FilePurpose;
import com.example.packhub.domain.file.service.FileService;
import com.example.packhub.domain.file.service.FileUsageValidator;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 메시지 보내기·받기 (12-4). 새 메시지와 읽음은 웹소켓으로 바로 알린다 (ChatPushService).
 * 프론트는 알림을 받거나 다시 연결했을 때, 마지막으로 받은 메시지 번호를 after로 보내 그 뒤 메시지를 받는다.
 * 메시지의 원본은 DB다. 웹소켓 알림을 놓쳐도 이 목록으로 빠짐없이 받는다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ChatMessageService {

	private final ChatRoomService chatRoomService;
	private final ChatParticipantRepository chatParticipantRepository;
	private final ChatMessageRepository chatMessageRepository;
	private final FileService fileService;
	private final FileUsageValidator fileUsageValidator;
	private final ChatPushService chatPushService;

	/**
	 * 메시지 보내기. content와 fileId 중 하나만 보낸다 (아니면 400 INVALID_INPUT). 보낼 수 없는 방은 409다:
	 * 상대가 나갔거나 탈퇴함 CHAT_OPPONENT_LEFT, 내가 차단함 CHAT_OPPONENT_BLOCKED, 상대가 나를 차단함 CHAT_SEND_NOT_ALLOWED.
	 * 파일은 내가 chat-file 용도로 올린 것만 된다. 보내도 내 읽음 위치는 옮기지 않는다
	 * (그사이 상대가 보낸, 아직 받지 않은 메시지가 읽음으로 바뀌지 않게).
	 *
	 * <p>나가기·탈퇴·차단도 방을 잠그고 바꾼다. 그래서 방을 먼저 잠그고 참여자를 읽어야, 그 뒤에 메시지가 끼지 않는다.
	 * READ_COMMITTED: 기본값(REPEATABLE READ)에서는 잠금을 기다린 뒤에도 트랜잭션 처음에 본 참여자 상태가 보인다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ChatMessageResponse send(Long memberId, Long chatRoomId, ChatMessageSendRequest request) {
		// 번호를 받기 전에 방을 잠가, 같은 방 메시지가 번호 순서대로 커밋되게 한다
		ChatRoom room = chatRoomService.lockRoom(chatRoomId);
		ChatParticipant me = chatRoomService.getParticipant(chatRoomId, memberId);
		String content = request.trimmedContent();
		if ((content == null) == (request.fileId() == null)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
		validateCanSend(me);

		ChatMessage message;
		File file = null;
		String preview;
		if (content != null) {
			message = ChatMessage.text(chatRoomId, memberId, content);
			preview = content;
		} else {
			fileUsageValidator.validate(memberId, FilePurpose.CHAT_FILE, List.of(request.fileId()));
			file = fileService.findFiles(List.of(request.fileId())).get(0);
			message = ChatMessage.file(chatRoomId, memberId, file.getFileId());
			preview = "파일: " + file.getOriginalName();
		}
		ChatMessage saved = chatMessageRepository.saveAndFlush(message);
		room.recordMessage(saved.getCreatedAt(), preview);
		ChatFileResponse fileResponse = file == null ? null
			: ChatFileResponse.of(file, fileService.viewUrl(file.getStorageKey()));
		chatPushService.pushMessage(saved, fileResponse);
		return ChatMessageResponse.of(saved, memberId, fileResponse);
	}

	private void validateCanSend(ChatParticipant me) {
		ChatParticipant opponent = chatParticipantRepository.findByChatRoomId(me.getChatRoomId()).stream()
			.filter(participant -> !participant.getMemberId().equals(me.getMemberId()))
			.findFirst()
			.orElseThrow(() -> new BusinessException(ErrorCode.CHAT_ROOM_NOT_FOUND));
		if (opponent.hasLeft()) {
			throw new BusinessException(ErrorCode.CHAT_OPPONENT_LEFT);
		}
		if (me.isBlocking()) {
			throw new BusinessException(ErrorCode.CHAT_OPPONENT_BLOCKED);
		}
		if (opponent.isBlocking()) {
			throw new BusinessException(ErrorCode.CHAT_SEND_NOT_ALLOWED);
		}
	}

	/**
	 * 메시지 목록. 항상 오래된 것부터 준다.
	 * <ul>
	 *   <li>after만: 그 번호 뒤에 온 새 메시지 (폴링)</li>
	 *   <li>before만: 그 번호 앞의 지난 메시지 (위로 스크롤)</li>
	 *   <li>둘 다 없음: 가장 최근 메시지 (방에 처음 들어왔을 때)</li>
	 * </ul>
	 * 받은 메시지 중 가장 뒤 번호까지 내가 읽은 것으로 바꾸고, 새로 읽었으면 상대에게 알린다. after·before를 같이 보내면 400 INVALID_INPUT.
	 */
	public ChatMessageListResponse getMessages(Long memberId, Long chatRoomId, Long after, Long before, int size) {
		ChatParticipant me = chatRoomService.getParticipant(chatRoomId, memberId);
		if (after != null && before != null) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
		PageRequest limit = PageRequest.of(0, size);
		List<ChatMessage> messages;
		if (after != null) {
			messages = chatMessageRepository
				.findByChatRoomIdAndChatMessageIdGreaterThanOrderByChatMessageIdAsc(chatRoomId, after, limit);
		} else {
			messages = new ArrayList<>(before != null
				? chatMessageRepository.findByChatRoomIdAndChatMessageIdLessThanOrderByChatMessageIdDesc(chatRoomId,
					before, limit)
				: chatMessageRepository.findByChatRoomIdOrderByChatMessageIdDesc(chatRoomId, limit));
			Collections.reverse(messages);
		}
		if (!messages.isEmpty()) {
			Long lastMessageId = messages.get(messages.size() - 1).getChatMessageId();
			if (chatParticipantRepository.readUpTo(me.getChatParticipantId(), lastMessageId) > 0) {
				chatPushService.pushRead(chatRoomId, memberId, lastMessageId);
			}
		}

		Map<Long, ChatFileResponse> files = findFiles(messages);
		List<ChatMessageResponse> responses = messages.stream()
			.map(message -> ChatMessageResponse.of(message, memberId,
				message.getFileId() == null ? null : files.get(message.getFileId())))
			.toList();
		return new ChatMessageListResponse(responses, messages.size() == size,
			chatRoomService.opponentLastReadMessageId(chatRoomId, memberId));
	}

	/** 파일 메시지들의 파일 정보와 조회 주소를 한 번에 가져온다 */
	private Map<Long, ChatFileResponse> findFiles(List<ChatMessage> messages) {
		List<Long> fileIds = messages.stream().map(ChatMessage::getFileId).filter(Objects::nonNull).distinct()
			.toList();
		if (fileIds.isEmpty()) {
			return Map.of();
		}
		return fileService.findFiles(fileIds).stream()
			.collect(Collectors.toMap(File::getFileId,
				file -> ChatFileResponse.of(file, fileService.viewUrl(file.getStorageKey())),
				(a, b) -> a));
	}
}
