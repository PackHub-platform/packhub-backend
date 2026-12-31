package com.example.packhub.domain.member.service;

import com.example.packhub.domain.admin.repository.MemberAdminMemoRepository;
import com.example.packhub.domain.chat.entity.ChatMessage;
import com.example.packhub.domain.chat.entity.ChatParticipant;
import com.example.packhub.domain.chat.entity.ChatRoom;
import com.example.packhub.domain.chat.repository.ChatMessageRepository;
import com.example.packhub.domain.chat.repository.ChatParticipantRepository;
import com.example.packhub.domain.chat.repository.ChatRoomRepository;
import com.example.packhub.domain.chat.service.ChatPushService;
import com.example.packhub.domain.company.service.CompanyService;
import com.example.packhub.domain.member.dto.WithdrawalRequest;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberStatus;
import com.example.packhub.domain.member.entity.MemberStatusHistory;
import com.example.packhub.domain.member.repository.MemberProfileRepository;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.member.repository.MemberStatusHistoryRepository;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.domain.subscription.service.SubscriptionService;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원 탈퇴 (10-6). 한 트랜잭션에서 아래를 모두 하고, 하나라도 실패하면 전부 취소한다.
 * 1. 이용권·카드 정리 (대철 SubscriptionService, 자동결제·미납 재시도 중지, 빌링키는 커밋 뒤 삭제)
 * 2. 업체 삭제 표시 (대철 CompanyService)
 * 3. 내가 쓴 글 모두 삭제 표시
 * 4. 채팅방: 방은 상대를 위해 남기고 나만 떠난다. 상대에게 "상대방이 탈퇴했습니다." 안내를 남기고, 상대는 더 보낼 수 없다
 * 5. 프로필 삭제, 회원은 WITHDRAWN으로 바꾸고 이름·이메일·휴대폰을 가린다 (같은 이메일·번호로 다시 가입 가능)
 * 6. 모든 기기 로그아웃 (Refresh Token 폐기). 이미 받은 Access Token은 만료(최대 30분)까지 남고, 결제는 대철 쪽이 막는다
 * 7. 관리자 메모(MemberAdminMemo) 삭제. 관리자가 메모에 적은 개인정보가 탈퇴 뒤에 남지 않게
 * 회원이 직접 탈퇴(withdraw)할 때와 관리자가 계정을 삭제(withdrawByAdmin, 15-2·15-3)할 때 같은 처리를 한다.
 * 결제 기록(Payment)·신고 기록은 지우지 않는다.
 *
 * <p>READ_COMMITTED인 이유: 1번이 회원 행을 잠그고 정기결제가 막 저장한 주문까지 봐야 하는데, 기본값(REPEATABLE READ)에서는
 * 잠금을 기다린 뒤에도 트랜잭션 처음에 본 데이터만 보인다. 1번 메서드는 이 트랜잭션에 참여해서 자기 격리 수준을 쓰지 못한다.
 * 결제 결과를 확인 중인 주문이 있으면 1번이 409 PAYMENT_RESULT_PENDING을 던지고, 잡지 않고 그대로 응답한다(잠시 뒤 다시 시도).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WithdrawalService {

	static final String OPPONENT_LEFT_MESSAGE = "상대방이 탈퇴했습니다.";

	private final MemberRepository memberRepository;
	private final MemberProfileRepository memberProfileRepository;
	private final PasswordEncoder passwordEncoder;
	private final RefreshTokenService refreshTokenService;
	private final SubscriptionService subscriptionService;
	private final CompanyService companyService;
	private final PostRepository postRepository;
	private final ChatParticipantRepository chatParticipantRepository;
	private final ChatRoomRepository chatRoomRepository;
	private final ChatMessageRepository chatMessageRepository;
	private final ChatPushService chatPushService;
	private final MemberStatusHistoryRepository memberStatusHistoryRepository;
	private final MemberAdminMemoRepository memberAdminMemoRepository;

	/** 비밀번호가 틀리면 400 CURRENT_PASSWORD_MISMATCH, 이미 탈퇴했으면 403 MEMBER_WITHDRAWN */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void withdraw(Long memberId, WithdrawalRequest request) {
		// 회원 행을 먼저 잠가, 관리자 삭제와 겹쳐도 탈퇴 처리가 두 번 돌지 않게 한다
		Member member = memberRepository.findForUpdateByMemberId(memberId)
			.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
		if (member.getStatus() == MemberStatus.WITHDRAWN) {
			throw new BusinessException(ErrorCode.MEMBER_WITHDRAWN);
		}
		if (!passwordEncoder.matches(request.password(), member.getPassword())) {
			throw new BusinessException(ErrorCode.CURRENT_PASSWORD_MISMATCH);
		}
		cleanUp(member);
	}

	/**
	 * 관리자 계정 삭제 (15-2·15-3). 비밀번호 없이 회원 탈퇴와 같은 처리를 하고, 상태 변경 이력에 사유와 처리한 관리자를 남긴다.
	 * 관리자 서비스가 회원 행을 잠근 READ_COMMITTED 트랜잭션 안에서 부른다 (이 트랜잭션에 참여한다).
	 *
	 * @param reason 삭제 사유. 관리자 서비스가 검사한 값(비지 않음, 500자 이하)
	 * @throws BusinessException MEMBER_NOT_FOUND(없는 회원), INVALID_MEMBER_STATUS_TRANSITION(이미 탈퇴한 회원),
	 *                           PAYMENT_RESULT_PENDING(결과 확인 중인 결제)
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void withdrawByAdmin(Long memberId, Long adminId, String reason) {
		Member member = memberRepository.findForUpdateByMemberId(memberId)
			.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
		MemberStatus from = member.getStatus();
		if (from == MemberStatus.WITHDRAWN) {
			throw new BusinessException(ErrorCode.INVALID_MEMBER_STATUS_TRANSITION);
		}
		cleanUp(member);
		memberStatusHistoryRepository.save(
			MemberStatusHistory.of(memberId, from, MemberStatus.WITHDRAWN, reason, adminId));
	}

	private void cleanUp(Member member) {
		Long memberId = member.getMemberId();
		// 대철과 정한 순서: 이용권·업체 정리를 맨 앞에서 (이용권 정리가 회원 행을 잠근다)
		subscriptionService.cancelForWithdrawal(memberId);
		companyService.deleteForWithdrawal(memberId);

		LocalDateTime now = LocalDateTime.now();
		postRepository.deleteAllByWriter(memberId, now);
		leaveChatRooms(memberId, now);
		memberProfileRepository.findById(memberId).ifPresent(memberProfileRepository::delete);
		member.withdraw(now);
		refreshTokenService.revokeAll(memberId);
		memberAdminMemoRepository.findByMemberId(memberId).ifPresent(memberAdminMemoRepository::delete);
	}

	private void leaveChatRooms(Long memberId, LocalDateTime now) {
		for (ChatParticipant me : chatParticipantRepository.findByMemberIdAndLeftAtIsNull(memberId)) {
			// 메시지를 보낼 때와 같은 순서로 방을 먼저 잠가, 안내 메시지가 번호 순서대로 들어가게 한다
			ChatRoom room = chatRoomRepository.findForUpdate(me.getChatRoomId()).orElseThrow();
			me.leave(now);
			ChatMessage notice = chatMessageRepository.save(ChatMessage.system(room.getChatRoomId(),
				OPPONENT_LEFT_MESSAGE));
			room.recordMessage(notice.getCreatedAt(), OPPONENT_LEFT_MESSAGE);
			chatPushService.pushMessage(notice, null);
		}
	}
}
