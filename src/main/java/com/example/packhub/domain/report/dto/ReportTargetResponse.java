package com.example.packhub.domain.report.dto;

/**
 * 신고 대상의 지금 상태 (관리자 상세). 신고 당시 정보는 targetSnapshot에 있다.
 *
 * @param ownerMemberId 신고당한 회원 (게시글 작성자, 업체 주인, 채팅 상대)
 * @param ownerName     그 회원의 이름. 없으면 null
 * @param title         게시글 제목, 업체명 또는 "OO의 대화"(채팅). 대상이 삭제됐으면 null
 * @param postType      게시글 종류. 게시글이 아니면 null
 * @param visibility    VISIBLE(노출) 또는 HIDDEN(숨김). 채팅이거나 대상이 삭제됐으면 null
 * @param deleted       대상이 삭제됐거나 없는지
 */
public record ReportTargetResponse(
	Long ownerMemberId,
	String ownerName,
	String title,
	String postType,
	String visibility,
	boolean deleted
) {

	public static ReportTargetResponse deletedTarget() {
		return new ReportTargetResponse(null, null, null, null, null, true);
	}
}
