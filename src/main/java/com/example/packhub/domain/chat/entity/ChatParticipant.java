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
import org.hibernate.annotations.DynamicUpdate;

/**
 * 채팅방 참여자와 방별 설정. 한 방에 두 명(채팅을 시작한 회원, 글 작성자 또는 업체 주인)이다.
 * lastReadMessageId까지 읽은 것으로 보고 안 읽은 수·"읽음" 표시를 계산한다.
 * 읽음 위치는 ChatParticipantRepository.readUpTo로만 바꾼다 (설정 덮어쓰기·위치 되돌림 방지).
 * 설정을 바꿀 때는 바뀐 칸만 UPDATE한다(@DynamicUpdate). 행 전체를 쓰면 그사이 옮겨진 읽음 위치를 예전 값으로 되돌린다.
 */
@Entity
@Getter
@DynamicUpdate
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

	/** 이 방을 떠난 시각. 채팅방 나가기(12-2)와 회원 탈퇴(10-6) 때 채운다. 탈퇴인지는 회원 상태로 구분한다 */
	private LocalDateTime leftAt;

	/** 이 방에서 내가 상대를 차단한 시각. 차단하지 않았으면 null */
	private LocalDateTime blockedAt;

	public static ChatParticipant join(Long chatRoomId, Long memberId) {
		ChatParticipant participant = new ChatParticipant();
		participant.chatRoomId = chatRoomId;
		participant.memberId = memberId;
		participant.isInfoPublic = false;
		participant.notificationEnabled = true;
		return participant;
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

	/** 이미 차단했으면 처음 차단한 시각을 그대로 둔다 */
	public void block(LocalDateTime now) {
		if (blockedAt == null) {
			this.blockedAt = now;
		}
	}

	public void unblock() {
		this.blockedAt = null;
	}

	public boolean isBlocking() {
		return blockedAt != null;
	}

	public boolean hasLeft() {
		return leftAt != null;
	}

	/** 나갔던 방에 다시 들어온다. 나갈 때 끈 내 정보 공개는 꺼진 채로 둔다 */
	public void rejoin() {
		this.leftAt = null;
	}

	/** 나가기·회원 탈퇴로 방을 떠난다. 내 정보 공개도 끈다 (떠난 뒤 연락처가 상대에게 계속 보이지 않게) */
	public void leave(LocalDateTime now) {
		this.leftAt = now;
		this.isInfoPublic = false;
	}
}
