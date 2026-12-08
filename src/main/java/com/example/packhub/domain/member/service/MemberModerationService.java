package com.example.packhub.domain.member.service;

import com.example.packhub.domain.member.dto.MemberStatusHistoryResponse;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberStatus;
import com.example.packhub.domain.member.entity.MemberStatusHistory;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.member.repository.MemberStatusHistoryRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자(15-2 일반회원 관리, 15-3 기업회원 관리, 15-5 신고 처리)가 호출하는 회원 상태 변경.
 * 권한 검사를 하지 않으므로 관리자 권한(/api/v1/admin/**)을 거친 서비스에서만 부른다.
 * 노션 "기말 시연 범위" 원칙: 다른 담당자는 Member 테이블에 직접 쓰지 않고 이 메서드를 호출한다.
 *
 * 바꿀 수 있는 것은 정지(ACTIVE → SUSPENDED)와 해제(SUSPENDED → ACTIVE)뿐이다. 탈퇴(WITHDRAWN)는 회원 탈퇴(10-6)에서만 한다.
 * 바꿀 때마다 MemberStatusHistory에 전·후 상태, 사유, 처리한 관리자를 남긴다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberModerationService {

	private static final int MAX_REASON_LENGTH = 500;

	private final MemberRepository memberRepository;
	private final MemberStatusHistoryRepository memberStatusHistoryRepository;
	private final RefreshTokenService refreshTokenService;

	/**
	 * 정지. 로그인과 토큰 재발급이 막히고, 모든 기기의 로그인(Refresh Token)을 폐기한다.
	 * 이미 받은 Access Token은 만료(최대 30분)까지 쓸 수 있다 (2026-12-07 결정).
	 *
	 * @param adminId 처리한 관리자의 memberId
	 * @param reason  정지 사유. 비었거나 500자를 넘으면 400 INVALID_INPUT
	 * @throws BusinessException MEMBER_NOT_FOUND(없는 회원), INVALID_MEMBER_STATUS_TRANSITION(이미 정지·탈퇴한 회원)
	 */
	@Transactional
	public void suspend(Long memberId, Long adminId, String reason) {
		changeStatus(memberId, adminId, reason, MemberStatus.ACTIVE, MemberStatus.SUSPENDED);
		refreshTokenService.revokeAll(memberId);
	}

	/**
	 * 정지 해제. 다시 로그인할 수 있다.
	 *
	 * @throws BusinessException MEMBER_NOT_FOUND(없는 회원), INVALID_MEMBER_STATUS_TRANSITION(정지 상태가 아닌 회원)
	 */
	@Transactional
	public void activate(Long memberId, Long adminId, String reason) {
		changeStatus(memberId, adminId, reason, MemberStatus.SUSPENDED, MemberStatus.ACTIVE);
	}

	/** 상태 변경 이력. 최근 것부터다. 없는 회원이면 404 MEMBER_NOT_FOUND */
	public List<MemberStatusHistoryResponse> getStatusHistory(Long memberId) {
		if (!memberRepository.existsById(memberId)) {
			throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
		}
		return memberStatusHistoryRepository.findByMemberIdOrderByMemberStatusHistoryIdDesc(memberId).stream()
			.map(MemberStatusHistoryResponse::from)
			.toList();
	}

	private void changeStatus(Long memberId, Long adminId, String reason, MemberStatus from, MemberStatus to) {
		if (reason == null || reason.isBlank() || reason.strip().length() > MAX_REASON_LENGTH) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
		Member member = memberRepository.findForUpdateByMemberId(memberId)
			.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
		if (member.getStatus() != from) {
			throw new BusinessException(ErrorCode.INVALID_MEMBER_STATUS_TRANSITION);
		}
		member.changeStatus(to);
		memberStatusHistoryRepository.save(MemberStatusHistory.of(memberId, from, to, reason.strip(), adminId));
	}
}
