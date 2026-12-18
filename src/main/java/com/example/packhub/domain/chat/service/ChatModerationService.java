package com.example.packhub.domain.chat.service;

import com.example.packhub.domain.chat.dto.ChatRoomReference;
import com.example.packhub.domain.chat.entity.ChatParticipant;
import com.example.packhub.domain.chat.entity.ChatRoom;
import com.example.packhub.domain.chat.repository.ChatParticipantRepository;
import com.example.packhub.domain.chat.repository.ChatRoomRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 신고(14-1)에서 부르는 채팅 확인 메서드. 노션 원칙대로 신고 담당(대철)은 채팅 표를 직접 읽지 않고 이 메서드를 부른다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatModerationService {

	private final ChatRoomRepository chatRoomRepository;
	private final ChatParticipantRepository chatParticipantRepository;

	/**
	 * 신고자가 참여한 채팅방인지 확인하고, 신고당하는 상대를 돌려준다 (Report.targetType = CHAT_ROOM).
	 * 없는 방이거나 신고자가 참여하지 않은 방이면 404 CHAT_ROOM_NOT_FOUND.
	 */
	public ChatRoomReference getReportTarget(Long chatRoomId, Long reporterId) {
		chatParticipantRepository.findByChatRoomIdAndMemberIdAndLeftAtIsNull(chatRoomId, reporterId)
			.orElseThrow(() -> new BusinessException(ErrorCode.CHAT_ROOM_NOT_FOUND));
		ChatRoom room = chatRoomRepository.findById(chatRoomId)
			.orElseThrow(() -> new BusinessException(ErrorCode.CHAT_ROOM_NOT_FOUND));
		Long reportedMemberId = chatParticipantRepository.findByChatRoomId(chatRoomId).stream()
			.map(ChatParticipant::getMemberId)
			.filter(memberId -> !memberId.equals(reporterId))
			.findFirst()
			.orElseThrow(() -> new BusinessException(ErrorCode.CHAT_ROOM_NOT_FOUND));
		return ChatRoomReference.of(room, reportedMemberId);
	}
}
