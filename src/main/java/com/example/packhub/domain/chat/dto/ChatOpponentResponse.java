package com.example.packhub.domain.chat.dto;

import com.example.packhub.domain.chat.entity.ChatParticipant;
import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberStatus;

/**
 * 대화 상대. 업체를 등록한 회원이면 업체명을, 아니면 회원 이름을 name으로 준다.
 * 연락처·이메일은 상대가 채팅방 설정에서 "내 정보 공개"를 켰을 때만 나오고, 껐으면 null이다.
 *
 * @param companyId 상대의 업체. 업체가 없으면 null
 * @param left      상대가 방을 나갔거나 탈퇴했으면 true. 메시지를 보낼 수 없다
 * @param withdrawn 상대가 탈퇴했으면 true. 이름은 "탈퇴한 회원"이다
 */
public record ChatOpponentResponse(
	Long memberId,
	String name,
	Long companyId,
	boolean isInfoPublic,
	String phone,
	String email,
	boolean left,
	boolean withdrawn
) {

	public static ChatOpponentResponse of(ChatParticipant participant, Member member, Company company) {
		String name = company != null ? company.getName() : member.getName();
		Long companyId = company != null ? company.getCompanyId() : null;
		boolean withdrawn = member.getStatus() == MemberStatus.WITHDRAWN;
		if (!participant.isInfoPublic() || withdrawn) {
			return new ChatOpponentResponse(member.getMemberId(), name, companyId, false, null, null,
				participant.hasLeft(), withdrawn);
		}
		return new ChatOpponentResponse(member.getMemberId(), name, companyId, true, member.getPhone(),
			member.getEmail(), participant.hasLeft(), false);
	}
}
