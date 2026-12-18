package com.example.packhub.domain.inquiry.service;

import com.example.packhub.domain.file.entity.FilePurpose;
import com.example.packhub.domain.file.service.FileService;
import com.example.packhub.domain.file.service.FileUsageValidator;
import com.example.packhub.domain.inquiry.dto.AdminInquiryResponse;
import com.example.packhub.domain.inquiry.dto.AdminInquirySearchRequest;
import com.example.packhub.domain.inquiry.dto.InquiryAnswerRequest;
import com.example.packhub.domain.inquiry.dto.InquiryAttachmentResponse;
import com.example.packhub.domain.inquiry.dto.InquiryCreateRequest;
import com.example.packhub.domain.inquiry.dto.InquiryDetailResponse;
import com.example.packhub.domain.inquiry.dto.InquiryIdResponse;
import com.example.packhub.domain.inquiry.dto.InquiryLinkResponse;
import com.example.packhub.domain.inquiry.dto.InquiryPageResponse;
import com.example.packhub.domain.inquiry.dto.InquirySummaryResponse;
import com.example.packhub.domain.inquiry.dto.MyInquirySearchRequest;
import com.example.packhub.domain.inquiry.entity.Inquiry;
import com.example.packhub.domain.inquiry.repository.InquiryRepository;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 1:1 문의: 작성 (13-4), 내 문의 내역·상세 (13-5), 관리자 조회·답변 (15-6).
 * TODO: 답변 알림 메일 발송 (메일 서버가 생기면), 문의 유형 값 기획 확정.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InquiryService {

	private static final Sort LATEST = Sort.by(Sort.Order.desc("inquiryId"));

	private final InquiryRepository inquiryRepository;
	private final MemberRepository memberRepository;
	private final FileService fileService;
	private final FileUsageValidator fileUsageValidator;

	/** 개인정보 확인을 하지 않았으면 400 PRIVACY_AGREEMENT_REQUIRED. 첨부파일은 본인이 INQUIRY_ATTACHMENT 용도로 올린 파일만 */
	@Transactional
	public InquiryIdResponse create(Long memberId, InquiryCreateRequest request) {
		if (!Boolean.TRUE.equals(request.privacyAgreed())) {
			throw new BusinessException(ErrorCode.PRIVACY_AGREEMENT_REQUIRED);
		}
		if (request.attachmentFileId() != null) {
			fileUsageValidator.validate(memberId, FilePurpose.INQUIRY_ATTACHMENT, List.of(request.attachmentFileId()));
		}
		Inquiry inquiry = inquiryRepository.save(Inquiry.write(memberId, request.inquiryType(), request.replyEmail(),
			request.title(), request.content(), request.attachmentFileId(), LocalDateTime.now()));
		return new InquiryIdResponse(inquiry.getInquiryId());
	}

	/** 내 문의, 최신 순 */
	public InquiryPageResponse getMine(Long memberId, MyInquirySearchRequest request) {
		return InquiryPageResponse.of(inquiryRepository.search(memberId, request.status(), null,
				PageRequest.of(request.page() - 1, request.size(), LATEST))
			.map(InquirySummaryResponse::from));
	}

	/** 내 문의만. 남의 문의이거나 없으면 404 INQUIRY_NOT_FOUND. 이전·다음 글도 내 문의 중에서 고른다 */
	public InquiryDetailResponse getMyInquiry(Long memberId, Long inquiryId) {
		Inquiry inquiry = inquiryRepository.findByInquiryIdAndMemberIdAndDeletedAtIsNull(inquiryId, memberId)
			.orElseThrow(() -> new BusinessException(ErrorCode.INQUIRY_NOT_FOUND));
		InquiryLinkResponse previous = inquiryRepository
			.findFirstByMemberIdAndInquiryIdLessThanAndDeletedAtIsNullOrderByInquiryIdDesc(memberId, inquiryId)
			.map(InquiryLinkResponse::from).orElse(null);
		InquiryLinkResponse next = inquiryRepository
			.findFirstByMemberIdAndInquiryIdGreaterThanAndDeletedAtIsNullOrderByInquiryIdAsc(memberId, inquiryId)
			.map(InquiryLinkResponse::from).orElse(null);
		return InquiryDetailResponse.of(inquiry, attachmentOf(inquiry), previous, next);
	}

	/** 전체 문의, 최신 순 */
	public InquiryPageResponse getInquiriesForAdmin(AdminInquirySearchRequest request) {
		return InquiryPageResponse.of(inquiryRepository.search(null, request.status(), likePattern(request.keyword()),
				PageRequest.of(request.page() - 1, request.size(), LATEST))
			.map(InquirySummaryResponse::from));
	}

	/** 없으면 404 INQUIRY_NOT_FOUND */
	public AdminInquiryResponse getInquiryForAdmin(Long inquiryId) {
		return toAdminResponse(getNotDeleted(inquiryId));
	}

	/** 답변 저장. 이미 답변했으면 덮어쓴다. 메일은 보내지 않는다 */
	@Transactional
	public AdminInquiryResponse answer(Long adminId, Long inquiryId, InquiryAnswerRequest request) {
		Inquiry inquiry = getNotDeleted(inquiryId);
		inquiry.answer(adminId, request.answerContent(), LocalDateTime.now());
		return toAdminResponse(inquiry);
	}

	private Inquiry getNotDeleted(Long inquiryId) {
		return inquiryRepository.findByInquiryIdAndDeletedAtIsNull(inquiryId)
			.orElseThrow(() -> new BusinessException(ErrorCode.INQUIRY_NOT_FOUND));
	}

	private AdminInquiryResponse toAdminResponse(Inquiry inquiry) {
		String memberName = memberRepository.findById(inquiry.getMemberId()).map(Member::getName).orElse(null);
		return AdminInquiryResponse.of(inquiry, memberName, attachmentOf(inquiry));
	}

	/** 첨부파일이 없거나 파일이 삭제됐으면 null */
	private InquiryAttachmentResponse attachmentOf(Inquiry inquiry) {
		if (inquiry.getAttachmentFileId() == null) {
			return null;
		}
		return fileService.findFiles(List.of(inquiry.getAttachmentFileId())).stream()
			.findFirst()
			.map(file -> new InquiryAttachmentResponse(file.getFileId(), file.getOriginalName(),
				fileService.viewUrl(file.getStorageKey())))
			.orElse(null);
	}

	/** 검색어의 %, _를 글자 그대로 찾도록 '!'로 이스케이프하고 앞뒤에 %를 붙인다. 검색어가 없으면 null */
	private String likePattern(String keyword) {
		if (keyword == null) {
			return null;
		}
		return "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
	}
}
