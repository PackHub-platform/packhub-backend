package com.example.packhub.domain.post.service;

import com.example.packhub.domain.category.entity.CategoryDomain;
import com.example.packhub.domain.category.service.CategoryService;
import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.company.repository.CompanyRepository;
import com.example.packhub.domain.favorite.repository.FavoriteRepository;
import com.example.packhub.domain.file.entity.File;
import com.example.packhub.domain.file.entity.FilePurpose;
import com.example.packhub.domain.file.service.FileService;
import com.example.packhub.domain.filter.entity.Region;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.post.dto.PostContactResponse;
import com.example.packhub.domain.post.dto.PostCreateResponse;
import com.example.packhub.domain.post.dto.PostPageResponse;
import com.example.packhub.domain.post.dto.PostUpdateResponse;
import com.example.packhub.domain.post.dto.PostWriterResponse;
import com.example.packhub.domain.post.dto.TradeDetailResponse;
import com.example.packhub.domain.post.dto.TradeSaveRequest;
import com.example.packhub.domain.post.dto.TradeSearchRequest;
import com.example.packhub.domain.post.dto.TradeSummaryResponse;
import com.example.packhub.domain.post.dto.TradeType;
import com.example.packhub.domain.post.entity.AttachType;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostAttachment;
import com.example.packhub.domain.post.entity.PostStatus;
import com.example.packhub.domain.post.entity.PostTrade;
import com.example.packhub.domain.post.entity.PostVisibility;
import com.example.packhub.domain.post.repository.PostAttachmentRepository;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.domain.post.repository.PostTradeRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 중고장터 (Post 중 postType = TRADE_SELL·TRADE_BUY, 피그마 7-1~7-4). API는 하나이고 tradeType으로 팔기·사기를 나눈다.
 * 의뢰·외주와 다른 점
 * - 로그인한 회원이면 누구나 쓴다 (원본화면대응표: 기업·일반회원 마이페이지 모두에 중고장터 탭). 업체가 있으면 글에 업체를 붙인다
 * - 카테고리는 중고거래 전용 목록(TRADE), 필터 3은 상품상태·거래조건(TradeCondition). 저장은 PostContentService가 맡는다
 * - 목록에 판매완료(CLOSED)도 나오고, 카드에 첫 번째 상품 사진을 붙인다
 * 마감(판매완료)·재게시·삭제·내 글 목록은 게시판 공통 API(/api/v1/posts)를 그대로 쓴다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TradeService {

	private final PostRepository postRepository;
	private final PostTradeRepository postTradeRepository;
	private final PostAttachmentRepository postAttachmentRepository;
	private final PostContentService postContentService;
	private final PostService postService;
	private final CategoryService categoryService;
	private final CompanyRepository companyRepository;
	private final MemberRepository memberRepository;
	private final FavoriteRepository favoriteRepository;
	private final FileService fileService;

	/**
	 * 등록하면 바로 게시(OPEN = 거래중)된다. 저장 순서: Post(번호 받기) → PostTrade·카테고리·필터·첨부(받은 번호 사용).
	 * 고를 수 없는 카테고리(중고거래 분류가 아님 등)면 400 INVALID_CATEGORY, 같은 파일을 두 번 넣으면 400 INVALID_INPUT.
	 */
	@Transactional
	public PostCreateResponse create(Long memberId, TradeSaveRequest request) {
		Map<Long, FilePurpose> filePurposes = postContentService.validate(memberId, request);
		Long companyId = companyRepository.findByMemberIdAndDeletedAtIsNull(memberId)
			.map(Company::getCompanyId)
			.orElse(null);

		Post post = postRepository.save(request.toPost(memberId, companyId));
		postTradeRepository.save(request.toPostTrade(post.getPostId()));
		postContentService.save(post.getPostId(), request, filePurposes);
		return PostCreateResponse.from(post);
	}

	/**
	 * 수정. 받은 값으로 전체를 바꾸고, 첨부도 보낸 목록으로 바꾼다. 팔기↔사기는 바꿀 수 없다 (다르면 400 INVALID_INPUT).
	 * 없거나 삭제된 글·중고장터가 아닌 글은 404 POST_NOT_FOUND, 남의 글은 403 FORBIDDEN, 판매완료 글은 409 POST_ALREADY_CLOSED.
	 */
	@Transactional
	public PostUpdateResponse update(Long memberId, Long postId, TradeSaveRequest request) {
		Post post = postService.findMine(memberId, postId);
		TradeType tradeType = TradeType.from(post.getPostType());
		if (tradeType == null) {
			throw new BusinessException(ErrorCode.POST_NOT_FOUND);
		}
		if (tradeType != request.tradeType()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
		if (post.getStatus() == PostStatus.CLOSED) {
			throw new BusinessException(ErrorCode.POST_ALREADY_CLOSED);
		}
		Map<Long, FilePurpose> filePurposes = postContentService.validate(memberId, request);

		PostTrade detail = postTradeRepository.findById(postId)
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
		request.applyTo(post);
		detail.update(request.toPostTrade(postId));
		postContentService.replace(postId, request, filePurposes);
		// 전용 칸·첨부만 바뀌어도 수정 시각은 갱신한다
		LocalDateTime now = LocalDateTime.now();
		postRepository.touch(postId, now);
		return PostUpdateResponse.of(post, now);
	}

	/**
	 * 중고장터 목록 (판매·구매 탭). 거래중과 판매완료를 모두 보여 주고, 카드마다 첫 번째 상품 사진 주소를 붙인다.
	 *
	 * @param memberId 로그인한 회원. 로그인하지 않았으면 null이고 favorited는 모두 false다
	 */
	public PostPageResponse<TradeSummaryResponse> search(TradeSearchRequest request, Long memberId) {
		boolean allCategories = request.categoryIds().isEmpty();
		List<Long> categoryIds = allCategories ? List.of()
			: categoryService.findFilterIds(request.categoryIds(), CategoryDomain.TRADE);
		// 전국(NATIONWIDE)은 지역 제한 없음이라, 하나라도 고르면 지역 조건을 걸지 않는다
		boolean allRegions = request.regions().isEmpty() || request.regions().contains(Region.NATIONWIDE);
		Page<TradeSummaryResponse> page = postRepository.searchTrades(request.tradeType().getPostType(),
			PostContentService.likePattern(request.keyword()), allCategories, categoryIds, allRegions,
			request.regions(), request.tradeConditions().isEmpty(), request.tradeConditions(), request.sort().name(),
			PageRequest.of(request.page() - 1, request.size()));

		List<Long> postIds = page.getContent().stream().map(TradeSummaryResponse::postId).toList();
		Map<Long, String> thumbnails = findThumbnailUrls(postIds);
		Set<Long> favoritePostIds = memberId == null || postIds.isEmpty() ? Set.of()
			: Set.copyOf(favoriteRepository.findPostIds(memberId, postIds));
		return PostPageResponse.of(page.map(card -> card.with(thumbnails.get(card.postId()),
			favoritePostIds.contains(card.postId()))));
	}

	/**
	 * 중고장터 상세. 판매완료된 글도 볼 수 있다. 없거나 숨김·삭제된 글, 중고장터가 아닌 글은 404 POST_NOT_FOUND.
	 *
	 * @param memberId 로그인한 회원. 로그인하지 않았으면 null이고 isMine·favorited는 false다
	 */
	public TradeDetailResponse getDetail(Long postId, Long memberId) {
		Post post = postRepository.findById(postId)
			.filter(found -> found.getDeletedAt() == null && found.getVisibility() == PostVisibility.VISIBLE)
			.filter(found -> TradeType.from(found.getPostType()) != null)
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
		PostTrade detail = postTradeRepository.findById(postId)
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
		Member writer = memberRepository.findById(post.getMemberId())
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
		PostWriterResponse writerResponse = post.getCompanyId() == null ? PostWriterResponse.withoutCompany(post)
			: companyRepository.findById(post.getCompanyId())
				.map(company -> PostWriterResponse.of(post, company))
				.orElseGet(() -> PostWriterResponse.withoutCompany(post));

		boolean isMine = post.getMemberId().equals(memberId);
		PostContactResponse contact = PostContactResponse.of(post, writer, post.isContactPublic() || isMine);
		boolean favorited = memberId != null && favoriteRepository.existsByMemberIdAndPostId(memberId, postId);
		return TradeDetailResponse.of(post, detail, postContentService.read(postId), isMine, favorited,
			writerResponse, contact);
	}

	/** 글마다 첫 번째 상품 사진(IMAGE)의 조회 주소. 사진이 없거나 지워진 파일이면 그 글은 빠진다 */
	private Map<Long, String> findThumbnailUrls(List<Long> postIds) {
		if (postIds.isEmpty()) {
			return Map.of();
		}
		Map<Long, Long> firstFileIds = new LinkedHashMap<>();
		postAttachmentRepository.findByPostIdInAndAttachTypeOrderByPostIdAscSortOrderAsc(postIds, AttachType.IMAGE)
			.forEach(attachment -> firstFileIds.putIfAbsent(attachment.getPostId(), attachment.getFileId()));
		Map<Long, File> files = fileService.findFiles(List.copyOf(firstFileIds.values())).stream()
			.collect(Collectors.toMap(File::getFileId, Function.identity()));
		return firstFileIds.entrySet().stream()
			.filter(entry -> files.containsKey(entry.getValue()))
			.collect(Collectors.toMap(Map.Entry::getKey,
				entry -> fileService.viewUrl(files.get(entry.getValue()).getStorageKey())));
	}
}
