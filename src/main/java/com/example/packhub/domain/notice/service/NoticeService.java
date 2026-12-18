package com.example.packhub.domain.notice.service;

import com.example.packhub.domain.file.entity.File;
import com.example.packhub.domain.file.entity.FilePurpose;
import com.example.packhub.domain.file.service.FileService;
import com.example.packhub.domain.file.service.FileUsageValidator;
import com.example.packhub.domain.notice.dto.AdminNoticeResponse;
import com.example.packhub.domain.notice.dto.AdminNoticeSearchRequest;
import com.example.packhub.domain.notice.dto.AdminNoticeSummaryResponse;
import com.example.packhub.domain.notice.dto.NoticeAttachmentResponse;
import com.example.packhub.domain.notice.dto.NoticeDetailResponse;
import com.example.packhub.domain.notice.dto.NoticeIdResponse;
import com.example.packhub.domain.notice.dto.NoticeLinkResponse;
import com.example.packhub.domain.notice.dto.NoticePageResponse;
import com.example.packhub.domain.notice.dto.NoticeSaveRequest;
import com.example.packhub.domain.notice.dto.NoticeSearchRequest;
import com.example.packhub.domain.notice.dto.NoticeSummaryResponse;
import com.example.packhub.domain.notice.entity.Notice;
import com.example.packhub.domain.notice.entity.NoticeStatus;
import com.example.packhub.domain.notice.repository.NoticeRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 공지사항: 사용자 조회 (13-2), 관리자 작성·수정 (15-8) */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NoticeService {

	/** 사용자 목록: 중요 공지 먼저, 그다음 최신 순 */
	private static final Sort USER_ORDER = Sort.by(Sort.Order.desc("isImportant"), Sort.Order.desc("noticeId"));
	/** 관리자 목록: 최신 순 */
	private static final Sort ADMIN_ORDER = Sort.by(Sort.Order.desc("noticeId"));

	private final NoticeRepository noticeRepository;
	private final FileService fileService;
	private final FileUsageValidator fileUsageValidator;

	/** 게시된 공지만 */
	public NoticePageResponse<NoticeSummaryResponse> getNotices(NoticeSearchRequest request) {
		return NoticePageResponse.of(noticeRepository.search(NoticeStatus.PUBLISHED, likePattern(request.keyword()),
				PageRequest.of(request.page() - 1, request.size(), USER_ORDER))
			.map(NoticeSummaryResponse::from));
	}

	/** 숨김·삭제됐거나 없는 공지는 404 NOTICE_NOT_FOUND. 이전·다음 글도 게시된 공지 중에서 고른다 */
	public NoticeDetailResponse getNotice(Long noticeId) {
		Notice notice = noticeRepository.findByNoticeIdAndStatusAndDeletedAtIsNull(noticeId, NoticeStatus.PUBLISHED)
			.orElseThrow(() -> new BusinessException(ErrorCode.NOTICE_NOT_FOUND));
		NoticeLinkResponse previous = noticeRepository
			.findFirstByNoticeIdLessThanAndStatusAndDeletedAtIsNullOrderByNoticeIdDesc(noticeId, NoticeStatus.PUBLISHED)
			.map(NoticeLinkResponse::from).orElse(null);
		NoticeLinkResponse next = noticeRepository
			.findFirstByNoticeIdGreaterThanAndStatusAndDeletedAtIsNullOrderByNoticeIdAsc(noticeId, NoticeStatus.PUBLISHED)
			.map(NoticeLinkResponse::from).orElse(null);
		return NoticeDetailResponse.of(notice, attachmentOf(notice), previous, next);
	}

	/** 숨김 포함 */
	public NoticePageResponse<AdminNoticeSummaryResponse> getNoticesForAdmin(AdminNoticeSearchRequest request) {
		return NoticePageResponse.of(noticeRepository.search(request.status(), likePattern(request.keyword()),
				PageRequest.of(request.page() - 1, request.size(), ADMIN_ORDER))
			.map(AdminNoticeSummaryResponse::from));
	}

	/** 숨김 포함. 삭제됐거나 없으면 404 NOTICE_NOT_FOUND */
	public AdminNoticeResponse getNoticeForAdmin(Long noticeId) {
		Notice notice = getNotDeleted(noticeId);
		return AdminNoticeResponse.of(notice, attachmentOf(notice));
	}

	/** 첨부파일은 작성하는 관리자가 notice-attachment 용도로 올린 파일만 받는다 */
	@Transactional
	public NoticeIdResponse create(Long adminId, NoticeSaveRequest request) {
		validateAttachment(adminId, request.attachmentFileId());
		Notice notice = noticeRepository.save(Notice.write(adminId, request.title(), request.content(),
			request.status(), request.important(), request.attachmentFileId()));
		return new NoticeIdResponse(notice.getNoticeId());
	}

	/**
	 * 요청으로 전체를 바꾼다. 첨부파일을 그대로 두면 다른 관리자가 올린 파일이어도 검사하지 않고,
	 * 새 파일로 바꿀 때만 수정하는 관리자가 올린 파일인지 확인한다.
	 */
	@Transactional
	public AdminNoticeResponse update(Long adminId, Long noticeId, NoticeSaveRequest request) {
		Notice notice = getNotDeleted(noticeId);
		if (!Objects.equals(notice.getAttachmentFileId(), request.attachmentFileId())) {
			validateAttachment(adminId, request.attachmentFileId());
		}
		notice.update(request.title(), request.content(), request.status(), request.important(),
			request.attachmentFileId());
		return AdminNoticeResponse.of(notice, attachmentOf(notice));
	}

	private Notice getNotDeleted(Long noticeId) {
		return noticeRepository.findByNoticeIdAndDeletedAtIsNull(noticeId)
			.orElseThrow(() -> new BusinessException(ErrorCode.NOTICE_NOT_FOUND));
	}

	private void validateAttachment(Long adminId, Long fileId) {
		if (fileId != null) {
			fileUsageValidator.validate(adminId, FilePurpose.NOTICE_ATTACHMENT, List.of(fileId));
		}
	}

	/** 첨부파일이 없거나 파일이 삭제됐으면 null */
	private NoticeAttachmentResponse attachmentOf(Notice notice) {
		if (notice.getAttachmentFileId() == null) {
			return null;
		}
		return fileService.findFiles(List.of(notice.getAttachmentFileId())).stream()
			.findFirst()
			.map(this::toAttachment)
			.orElse(null);
	}

	private NoticeAttachmentResponse toAttachment(File file) {
		return new NoticeAttachmentResponse(file.getFileId(), file.getOriginalName(),
			fileService.downloadUrl(file.getStorageKey(), file.getOriginalName()));
	}

	/** 검색어의 %, _를 글자 그대로 찾도록 '!'로 이스케이프하고 앞뒤에 %를 붙인다. 검색어가 없으면 null */
	private String likePattern(String keyword) {
		if (keyword == null) {
			return null;
		}
		return "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
	}
}
