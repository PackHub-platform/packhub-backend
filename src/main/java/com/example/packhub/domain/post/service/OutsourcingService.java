package com.example.packhub.domain.post.service;

import com.example.packhub.domain.category.entity.CategoryDomain;
import com.example.packhub.domain.category.service.CategoryService;
import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.company.repository.CompanyRepository;
import com.example.packhub.domain.favorite.repository.FavoriteRepository;
import com.example.packhub.domain.file.entity.FilePurpose;
import com.example.packhub.domain.filter.entity.Region;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.member.service.CompanyMemberValidator;
import com.example.packhub.domain.post.dto.OutsourcingDetailResponse;
import com.example.packhub.domain.post.dto.OutsourcingSaveRequest;
import com.example.packhub.domain.post.dto.OutsourcingSearchRequest;
import com.example.packhub.domain.post.dto.OutsourcingSummaryResponse;
import com.example.packhub.domain.post.dto.PostContactResponse;
import com.example.packhub.domain.post.dto.PostCreateResponse;
import com.example.packhub.domain.post.dto.PostPageResponse;
import com.example.packhub.domain.post.dto.PostUpdateResponse;
import com.example.packhub.domain.post.dto.PostWriterResponse;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostOutsourcing;
import com.example.packhub.domain.post.entity.PostStatus;
import com.example.packhub.domain.post.entity.PostType;
import com.example.packhub.domain.post.entity.PostVisibility;
import com.example.packhub.domain.post.repository.PostOutsourcingRepository;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 외주 (Post 중 postType = OUTSOURCING, 피그마 8-1~8-3).
 * 의뢰와 흐름이 같다: 등록은 업체를 등록한 기업회원만 (원본화면대응표에서 외주는 기업회원 메뉴에만 있음),
 * 등록하면 바로 게시(OPEN), 담당자 연락처는 상세 조회 때 작성자 회원정보를 읽는다.
 * 카테고리·필터·첨부는 PostContentService가 맡고, 여기서는 외주 전용 칸(PostOutsourcing)만 다룬다.
 * 마감·재게시·삭제·내 글 목록은 게시판 공통 API(/api/v1/posts)를 그대로 쓴다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OutsourcingService {

	private final PostRepository postRepository;
	private final PostOutsourcingRepository postOutsourcingRepository;
	private final PostContentService postContentService;
	private final PostService postService;
	private final CategoryService categoryService;
	private final CompanyRepository companyRepository;
	private final CompanyMemberValidator companyMemberValidator;
	private final MemberRepository memberRepository;
	private final FavoriteRepository favoriteRepository;

	/**
	 * 등록하면 바로 게시(OPEN)된다. 저장 순서: Post(번호 받기) → PostOutsourcing·카테고리·필터·첨부(받은 번호 사용).
	 * 기업회원이 아니면 403 COMPANY_MEMBER_REQUIRED, 업체가 없으면 403 COMPANY_REGISTRATION_REQUIRED,
	 * 고를 수 없는 카테고리면 400 INVALID_CATEGORY, 같은 파일을 두 번 넣으면 400 INVALID_INPUT.
	 */
	@Transactional
	public PostCreateResponse create(Long memberId, OutsourcingSaveRequest request) {
		companyMemberValidator.validate(memberId);
		Company company = companyRepository.findByMemberIdAndDeletedAtIsNull(memberId)
			.orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_REGISTRATION_REQUIRED));
		Map<Long, FilePurpose> filePurposes = postContentService.validate(memberId, request);

		Post post = postRepository.save(request.toPost(memberId, company.getCompanyId()));
		postOutsourcingRepository.save(request.toPostOutsourcing(post.getPostId()));
		postContentService.save(post.getPostId(), request, filePurposes);
		return PostCreateResponse.from(post);
	}

	/**
	 * 외주 수정. 받은 값으로 전체를 바꾸고, 첨부도 보낸 목록으로 바꾼다.
	 * 없거나 삭제된 글·외주가 아닌 글은 404 POST_NOT_FOUND, 남의 글은 403 FORBIDDEN, 마감된 글은 409 POST_ALREADY_CLOSED.
	 */
	@Transactional
	public PostUpdateResponse update(Long memberId, Long postId, OutsourcingSaveRequest request) {
		Post post = postService.findMine(memberId, postId);
		if (post.getPostType() != PostType.OUTSOURCING) {
			throw new BusinessException(ErrorCode.POST_NOT_FOUND);
		}
		if (post.getStatus() == PostStatus.CLOSED) {
			throw new BusinessException(ErrorCode.POST_ALREADY_CLOSED);
		}
		Map<Long, FilePurpose> filePurposes = postContentService.validate(memberId, request);

		PostOutsourcing detail = postOutsourcingRepository.findById(postId)
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
		checkChangedDates(detail, request);

		request.applyTo(post);
		detail.update(request.toPostOutsourcing(postId));
		postContentService.replace(postId, request, filePurposes);
		// 외주 전용 칸·첨부만 바뀌어도 수정 시각은 갱신한다
		LocalDateTime now = LocalDateTime.now();
		postRepository.touch(postId, now);
		return PostUpdateResponse.of(post, now);
	}

	/**
	 * 수정할 때 날짜는 바꾼 경우에만 "오늘부터"를 검사한다 (의뢰와 같음). 바꾼 날짜가 오늘보다 앞이면 400 INVALID_INPUT
	 */
	private void checkChangedDates(PostOutsourcing detail, OutsourcingSaveRequest request) {
		LocalDate today = LocalDate.now();
		if (isChangedToPast(detail.getDesiredDeliveryDate(), request.desiredDeliveryDate(), today)
			|| isChangedToPast(detail.getWorkStartDate(), request.workStartDate(), today)
			|| isChangedToPast(detail.getMaterialReadyDate(), request.materialReadyDate(), today)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
	}

	private boolean isChangedToPast(LocalDate before, LocalDate after, LocalDate today) {
		return !after.equals(before) && after.isBefore(today);
	}

	/**
	 * 외주 목록. 게시 중(OPEN)인 외주만 검색어·카테고리·필터로 찾고 정렬해서 한 페이지만 돌려준다.
	 *
	 * @param memberId 로그인한 회원. 로그인하지 않았으면 null이고 favorited는 모두 false다
	 */
	public PostPageResponse<OutsourcingSummaryResponse> search(OutsourcingSearchRequest request, Long memberId) {
		boolean allCategories = request.categoryIds().isEmpty();
		List<Long> categoryIds = allCategories ? List.of()
			: categoryService.findFilterIds(request.categoryIds(), CategoryDomain.COMMON);
		// 전국(NATIONWIDE)은 지역 제한 없음이라, 하나라도 고르면 지역 조건을 걸지 않는다
		boolean allRegions = request.regions().isEmpty() || request.regions().contains(Region.NATIONWIDE);
		Page<OutsourcingSummaryResponse> page = postRepository.searchOutsourcings(
			PostContentService.likePattern(request.keyword()), allCategories, categoryIds, allRegions, request.regions(),
			request.productionConditions().isEmpty(), request.productionConditions(), request.certTypes().isEmpty(),
			request.certTypes(), request.sort().name(), LocalDate.now(),
			PageRequest.of(request.page() - 1, request.size()));

		Set<Long> favoritePostIds = memberId == null || page.isEmpty() ? Set.of()
			: Set.copyOf(favoriteRepository.findPostIds(memberId,
				page.getContent().stream().map(OutsourcingSummaryResponse::postId).toList()));
		return PostPageResponse.of(page.map(card -> card.withFavorited(favoritePostIds.contains(card.postId()))));
	}

	/**
	 * 외주 상세. 마감(CLOSED)된 외주도 볼 수 있다. 없거나 숨김·삭제된 외주는 404 POST_NOT_FOUND.
	 *
	 * @param memberId 로그인한 회원. 로그인하지 않았으면 null이고 isMine·favorited는 false다
	 */
	public OutsourcingDetailResponse getDetail(Long postId, Long memberId) {
		Post post = postRepository
			.findByPostIdAndPostTypeAndVisibilityAndDeletedAtIsNull(postId, PostType.OUTSOURCING, PostVisibility.VISIBLE)
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
		PostOutsourcing detail = postOutsourcingRepository.findById(postId)
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
		Company company = companyRepository.findById(post.getCompanyId())
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
		Member writer = memberRepository.findById(post.getMemberId())
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));

		boolean isMine = post.getMemberId().equals(memberId);
		PostContactResponse contact = PostContactResponse.of(post, writer, company, post.isContactPublic() || isMine);
		boolean favorited = memberId != null && favoriteRepository.existsByMemberIdAndPostId(memberId, postId);
		return OutsourcingDetailResponse.of(post, detail, postContentService.read(postId), isMine, favorited,
			PostWriterResponse.of(post, company), contact);
	}
}
