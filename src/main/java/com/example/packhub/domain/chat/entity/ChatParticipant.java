package com.example.packhub.domain.chat.entity;

import com.example.packhub.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 채팅방 참여자와 방별 설정. 한 방에 두 명(채팅을 시작한 회원, 글 작성자 또는 업체 주인)이다.
 * lastReadMessageId까지 읽은 것으로 보고 안 읽은 수·"읽음" 표시를 계산한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatParticipant extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long chatParticipantId;

	@Column(nullable = false)
	private Long chatRoomId;

	@Column(nullable = false)
	private Long memberId;

	/** 채팅방 설정 "내 정보 공개". 켜면 상대에게 내 연락처·이메일을 보여 준다 */
	@Column(nullable = false)
	private boolean isInfoPublic;

	/** 채팅방 설정 "이 채팅방 알림" */
	@Column(nullable = false)
	private boolean notificationEnabled;

	/** 마지막으로 읽은 메시지. 아직 하나도 안 읽었으면 null */
	private Long lastReadMessageId;

	/** 나가기는 이번 범위에 없어 쓰지 않는다 */
	private LocalDateTime leftAt;

	public static ChatParticipant join(Long chatRoomId, Long memberId) {
		ChatParticipant participant = new ChatParticipant();
		participant.chatRoomId = chatRoomId;
		participant.memberId = memberId;
		participant.isInfoPublic = false;
		participant.notificationEnabled = true;
		return participant;
	}

	/** 이 번호까지 읽음. 이미 더 뒤까지 읽었으면 그대로 둔다 (늦게 도착한 요청이 읽음을 되돌리지 않게) */
	public void readUpTo(Long chatMessageId) {
		if (chatMessageId != null && (lastReadMessageId == null || chatMessageId > lastReadMessageId)) {
			this.lastReadMessageId = chatMessageId;
		}
	}

	/** 보낸 값만 바꾼다. null이면 그 설정은 그대로 둔다 */
	public void changeSettings(Boolean isInfoPublic, Boolean notificationEnabled) {
		if (isInfoPublic != null) {
			this.isInfoPublic = isInfoPublic;
		}
		if (notificationEnabled != null) {
			this.notificationEnabled = notificationEnabled;
		}
	}
}
