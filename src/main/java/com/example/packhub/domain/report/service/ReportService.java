package com.example.packhub.domain.report.service;

import com.example.packhub.domain.chat.dto.ChatRoomReference;
import com.example.packhub.domain.chat.service.ChatModerationService;
import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.company.entity.CompanyVisibility;
import com.example.packhub.domain.company.repository.CompanyRepository;
import com.example.packhub.domain.file.entity.FilePurpose;
import com.example.packhub.domain.file.service.FileService;
import com.example.packhub.domain.file.service.FileUsageValidator;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.post.dto.PostReference;
import com.example.packhub.domain.post.entity.PostType;
import com.example.packhub.domain.post.entity.PostVisibility;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.domain.post.service.PostModerationService;
import com.example.packhub.domain.report.dto.AdminReportResponse;
import com.example.packhub.domain.report.dto.AdminReportSearchRequest;
import com.example.packhub.domain.report.dto.ReportCreateRequest;
import com.example.packhub.domain.report.dto.ReportEvidenceResponse;
import com.example.packhub.domain.report.dto.ReportHandleRequest;
import com.example.packhub.domain.report.dto.ReportIdResponse;
import com.example.packhub.domain.report.dto.ReportPageResponse;
import com.example.packhub.domain.report.dto.ReportSummaryResponse;
import com.example.packhub.domain.report.dto.ReportTargetResponse;
import com.example.packhub.domain.report.entity.Report;
import com.example.packhub.domain.report.entity.ReportAction;
import com.example.packhub.domain.report.entity.ReportStatus;
import com.example.packhub.domain.report.entity.ReportTargetType;
import com.example.packhub.domain.report.repository.ReportRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 신고 접수 (14-1)와 관리자 신고 처리 (15-5). 대상은 업체·게시글·채팅방이다.
 * 게시글은 승완 담당이라 바꿀 때(숨김·삭제)는 PostModerationService를 부르고 Post 테이블에 직접 쓰지 않는다.
 * 관리자 화면에서 삭제된 글까지 확인할 때만 PostRepository로 읽는다 (PostModerationService.getPost는 삭제된 글이면 예외를 던지는데,
 * 같은 트랜잭션 안에서 그 예외를 잡으면 트랜잭션이 롤백 전용으로 표시돼 처리 결과를 저장할 수 없다).
 * 채팅방은 승완 담당이라 ChatModerationService.getReportTarget으로만 확인한다.
 * TODO: 신고 사유 값은 대표님 확인 후 확정.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

	private static final Sort LATEST = Sort.by(Sort.Order.desc("reportId"));

	private final ReportRepository reportRepository;
	private final CompanyRepository companyRepository;
	private final MemberRepository memberRepository;
	private final PostModerationService postModerationService;
	private final PostRepository postRepository;
	private final ChatModerationService chatModerationService;
	private final FileService fileService;
	private final FileUsageValidator fileUsageValidator;

	/**
	 * 대상이 없거나 숨김·삭제됐으면 404 (POST_NOT_FOUND, COMPANY_NOT_FOUND), 본인 글·업체면 400 CANNOT_REPORT_OWN,
	 * 같은 대상을 신고하고 처리 대기 중이면 409 REPORT_ALREADY_SUBMITTED.
	 * 증빙자료는 본인이 REPORT_EVIDENCE 용도로 올린 파일만 받는다.
	 * 같은 신고가 동시에 두 번 와도 한 건만 저장되도록 신고자 회원 행을 맨 먼저 잠근다. 잠금을 기다린 뒤에는 앞 요청이 저장한
	 * 신고가 보여야 한다. 지금은 잠금이 첫 조회라 기본 격리 수준에서도 보이지만, 잠금 앞에 조회가 생기면 MySQL 기본
	 * REPEATABLE READ에서는 그 시점의 데이터를 계속 봐서 놓치므로 결제와 같이 READ_COMMITTED로 실행한다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ReportIdResponse submit(Long reporterId, ReportCreateRequest request) {
		memberRepository.findForUpdateByMemberId(reporterId);
		String snapshot = switch (request.targetType()) {
			case POST -> {
				PostReference post = postModerationService.getReportTarget(request.targetId());
				validateNotOwn(post.memberId(), reporterId);
				yield boardName(post.postType()) + " / " + post.title();
			}
			case COMPANY -> {
				Company company = companyRepository.findByCompanyIdAndVisibilityAndDeletedAtIsNull(
						request.targetId(), CompanyVisibility.VISIBLE)
					.orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_NOT_FOUND));
				validateNotOwn(company.getMemberId(), reporterId);
				yield "업체 / " + company.getName();
			}
			case CHAT_ROOM -> {
				ChatRoomReference room = chatModerationService.getReportTarget(request.targetId(), reporterId);
				yield "채팅 / " + chatTitle(room.reportedMemberId());
			}
		};
		if (reportRepository.existsByReporterIdAndTargetTypeAndTargetIdAndStatus(reporterId, request.targetType(),
			request.targetId(), ReportStatus.PENDING)) {
			throw new BusinessException(ErrorCode.REPORT_ALREADY_SUBMITTED);
		}
		if (request.evidenceFileId() != null) {
			fileUsageValidator.validate(reporterId, FilePurpose.REPORT_EVIDENCE, List.of(request.evidenceFileId()));
		}
		Report report = reportRepository.save(Report.submit(reporterId, request.targetType(), request.targetId(),
			truncate(snapshot), request.reason(), request.content(), request.evidenceFileId()));
		return new ReportIdResponse(report.getReportId());
	}

	/** 최신 순 */
	public ReportPageResponse getReports(AdminReportSearchRequest request) {
		return ReportPageResponse.of(reportRepository.search(request.status(), request.targetType(),
				PageRequest.of(request.page() - 1, request.size(), LATEST))
			.map(ReportSummaryResponse::from));
	}

	/** 없으면 404 REPORT_NOT_FOUND */
	public AdminReportResponse getReport(Long reportId) {
		Report report = reportRepository.findById(reportId)
			.orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND));
		return toResponse(report);
	}

	/**
	 * 정상(NONE)은 대상을 그대로 두고 REJECTED, 숨김·삭제는 대상에 조치하고 RESOLVED.
	 * 대상이 이미 그 상태(이미 숨김, 이미 삭제)면 조치는 건너뛰고 신고만 처리한다.
	 * 이미 처리한 신고는 409 REPORT_ALREADY_HANDLED.
	 */
	@Transactional
	public AdminReportResponse handle(Long adminId, Long reportId, ReportHandleRequest request) {
		Report report = reportRepository.findForUpdate(reportId)
			.orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND));
		if (!report.isPending()) {
			throw new BusinessException(ErrorCode.REPORT_ALREADY_HANDLED);
		}
		if (report.getTargetType() == ReportTargetType.CHAT_ROOM && request.action() != ReportAction.NONE) {
			throw new BusinessException(ErrorCode.INVALID_REPORT_ACTION);
		}
		if (request.action() != ReportAction.NONE) {
			switch (report.getTargetType()) {
				case POST -> applyToPost(report.getTargetId(), request.action());
				case COMPANY -> applyToCompany(report.getTargetId(), request.action());
				case CHAT_ROOM -> throw new IllegalStateException("채팅방 신고는 정상(NONE)만 처리한다");
			}
		}
		report.handle(adminId, request.action(), request.adminMemo(), LocalDateTime.now());
		return toResponse(report);
	}

	private void applyToPost(Long postId, ReportAction action) {
		Optional<PostReference> post = findPost(postId);
		if (post.isEmpty()) {
			return;
		}
		if (action == ReportAction.DELETE) {
			postModerationService.delete(postId);
		} else if (post.get().visibility() == PostVisibility.VISIBLE) {
			postModerationService.hide(postId);
		}
	}

	private void applyToCompany(Long companyId, ReportAction action) {
		Optional<Company> company = companyRepository.findById(companyId).filter(found -> !found.isDeleted());
		if (company.isEmpty()) {
			return;
		}
		if (action == ReportAction.DELETE) {
			company.get().delete(LocalDateTime.now());
		} else {
			company.get().hide();
		}
	}

	private AdminReportResponse toResponse(Report report) {
		return AdminReportResponse.of(report, memberName(report.getReporterId()), targetOf(report),
			evidenceOf(report));
	}

	private ReportTargetResponse targetOf(Report report) {
		return switch (report.getTargetType()) {
			case POST -> findPost(report.getTargetId())
				.map(post -> new ReportTargetResponse(post.memberId(), memberName(post.memberId()), post.title(),
					post.postType().name(), post.visibility().name(), false))
				.orElseGet(ReportTargetResponse::deletedTarget);
			case COMPANY -> companyRepository.findById(report.getTargetId())
				.filter(company -> !company.isDeleted())
				.map(company -> new ReportTargetResponse(company.getMemberId(), memberName(company.getMemberId()),
					company.getName(), null, company.getVisibility().name(), false))
				.orElseGet(ReportTargetResponse::deletedTarget);
			case CHAT_ROOM -> chatTarget(report);
		};
	}

	/**
	 * 채팅방은 지우거나 나가는 기능이 없어 신고자가 언제나 참여 중이므로 getReportTarget으로 상대를 다시 찾는다.
	 * 나중에 채팅방 나가기가 생기면 신고당한 회원을 신고 시점에 따로 남겨야 한다. 그러지 않으면 신고자가 나간 방은
	 * 여기서 404가 나서, 관리자 상세뿐 아니라 처리(handle, 마지막에 응답을 만들며 여기를 부른다)까지 롤백된다.
	 */
	private ReportTargetResponse chatTarget(Report report) {
		Long reportedMemberId = chatModerationService.getReportTarget(report.getTargetId(), report.getReporterId())
			.reportedMemberId();
		return new ReportTargetResponse(reportedMemberId, memberName(reportedMemberId),
			chatTitle(reportedMemberId), null, null, false);
	}

	/** 채팅 화면의 상대 이름과 같게, 업체가 있으면 업체명, 없으면 회원 이름으로 "OO의 대화" */
	private String chatTitle(Long memberId) {
		String name = companyRepository.findByMemberIdAndDeletedAtIsNull(memberId)
			.map(Company::getName)
			.orElseGet(() -> memberName(memberId));
		return name + "의 대화";
	}

	/** 숨긴 글도 찾는다. 없거나 삭제된 글이면 빈 값 */
	private Optional<PostReference> findPost(Long postId) {
		return postRepository.findById(postId)
			.filter(post -> post.getDeletedAt() == null)
			.map(PostReference::from);
	}

	private ReportEvidenceResponse evidenceOf(Report report) {
		if (report.getEvidenceFileId() == null) {
			return null;
		}
		return fileService.findFiles(List.of(report.getEvidenceFileId())).stream()
			.findFirst()
			.map(file -> new ReportEvidenceResponse(file.getFileId(), file.getOriginalName(),
				fileService.viewUrl(file.getStorageKey())))
			.orElse(null);
	}

	private String memberName(Long memberId) {
		return memberRepository.findById(memberId).map(Member::getName).orElse(null);
	}

	private static void validateNotOwn(Long ownerId, Long reporterId) {
		if (ownerId.equals(reporterId)) {
			throw new BusinessException(ErrorCode.CANNOT_REPORT_OWN);
		}
	}

	/** 신고 화면의 게시판 이름 (예: "중고거래 / 중고 그라비아 인쇄기 판매") */
	private static String boardName(PostType postType) {
		return switch (postType) {
			case REQUEST -> "의뢰";
			case JOB_OFFER, JOB_SEEK -> "구인구직";
			case TRADE_SELL, TRADE_BUY -> "중고거래";
			case OUTSOURCING -> "외주";
		};
	}

	private static String truncate(String snapshot) {
		return snapshot.length() <= Report.SNAPSHOT_LENGTH ? snapshot : snapshot.substring(0, Report.SNAPSHOT_LENGTH);
	}
}
