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
import com.example.packhub.domain.member.service.CompanyMemberValidator;
import com.example.packhub.domain.post.dto.JobDetailResponse;
import com.example.packhub.domain.post.dto.JobSaveRequest;
import com.example.packhub.domain.post.dto.JobSearchRequest;
import com.example.packhub.domain.post.dto.JobSummaryResponse;
import com.example.packhub.domain.post.dto.JobType;
import com.example.packhub.domain.post.dto.PostContactResponse;
import com.example.packhub.domain.post.dto.PostCreateResponse;
import com.example.packhub.domain.post.dto.PostPageResponse;
import com.example.packhub.domain.post.dto.PostUpdateResponse;
import com.example.packhub.domain.post.dto.PostWriterResponse;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostJob;
import com.example.packhub.domain.post.entity.PostJobQualification;
import com.example.packhub.domain.post.entity.PostStatus;
import com.example.packhub.domain.post.entity.PostVisibility;
import com.example.packhub.domain.post.entity.QualificationType;
import com.example.packhub.domain.post.repository.PostJobQualificationRepository;
import com.example.packhub.domain.post.repository.PostJobRepository;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 구인구직 (Post 중 postType = JOB_OFFER·JOB_SEEK, 피그마 6-1~6-5). API는 하나이고 jobType으로 구인·구직을 나눈다.
 * 의뢰·외주·중고장터와 다른 점
 * - 구인은 업체를 등록한 기업회원만, 구직은 로그인한 회원이면 누구나 쓴다 (2026-12-07 결정). 구직 글에는 업체를 붙이지 않는다
 * - 카테고리는 직무 분류(JOB), 필터 3은 추가조건(JobCondition). 저장은 PostContentService가 맡는다
 * - 기술·자격(PostJobQualification)을 여러 줄 받는다
 * 마감·재게시·삭제·내 글 목록은 게시판 공통 API(/api/v1/posts)를 그대로 쓴다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JobService {

	private final PostRepository postRepository;
	private final PostJobRepository postJobRepository;
	private final PostJobQualificationRepository postJobQualificationRepository;
	private final PostContentService postContentService;
	private final PostService postService;
	private final CategoryService categoryService;
	private final CompanyRepository companyRepository;
	private final CompanyMemberValidator companyMemberValidator;
	private final MemberRepository memberRepository;
	private final FavoriteRepository favoriteRepository;
	private final FileService fileService;

	/**
	 * 등록하면 바로 게시(OPEN)된다. 저장 순서: Post(번호 받기) → PostJob·기술·자격·카테고리·필터·첨부(받은 번호 사용).
	 * 구인인데 기업회원이 아니면 403 COMPANY_MEMBER_REQUIRED, 업체가 없으면 403 COMPANY_REGISTRATION_REQUIRED.
	 * 고를 수 없는 카테고리(직무 분류가 아님 등)면 400 INVALID_CATEGORY, 같은 파일을 두 번 넣으면 400 INVALID_INPUT.
	 */
	@Transactional
	public PostCreateResponse create(Long memberId, JobSaveRequest request) {
		Long companyId = null;
		if (request.jobType() == JobType.OFFER) {
			companyMemberValidator.validate(memberId);
			companyId = companyRepository.findByMemberIdAndDeletedAtIsNull(memberId)
				.map(Company::getCompanyId)
				.orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_REGISTRATION_REQUIRED));
		}
		Map<Long, FilePurpose> filePurposes = postContentService.validate(memberId, request);

		Post post = postRepository.save(request.toPost(memberId, companyId));
		postJobRepository.save(request.toPostJob(post.getPostId()));
		postJobQualificationRepository.saveAll(request.toQualifications(post.getPostId()));
		postContentService.save(post.getPostId(), request, filePurposes);
		return PostCreateResponse.from(post);
	}

	/**
	 * 수정. 받은 값으로 전체를 바꾸고, 기술·자격·첨부도 보낸 목록으로 바꾼다. 구인↔구직은 바꿀 수 없다 (다르면 400 INVALID_INPUT).
	 * 없거나 삭제된 글·구인구직이 아닌 글은 404 POST_NOT_FOUND, 남의 글은 403 FORBIDDEN, 마감된 글은 409 POST_ALREADY_CLOSED.
	 */
	@Transactional
	public PostUpdateResponse update(Long memberId, Long postId, JobSaveRequest request) {
		Post post = postService.findMine(memberId, postId);
		JobType jobType = JobType.from(post.getPostType());
		if (jobType == null) {
			throw new BusinessException(ErrorCode.POST_NOT_FOUND);
		}
		if (jobType != request.jobType()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
		if (post.getStatus() == PostStatus.CLOSED) {
			throw new BusinessException(ErrorCode.POST_ALREADY_CLOSED);
		}
		Map<Long, FilePurpose> filePurposes = postContentService.validate(memberId, request);

		PostJob detail = postJobRepository.findById(postId)
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
		request.applyTo(post);
		detail.update(request.toPostJob(postId));
		postJobQualificationRepository.deleteByPostId(postId);
		postJobQualificationRepository.saveAll(request.toQualifications(postId));
		postContentService.replace(postId, request, filePurposes);
		// 전용 칸·첨부만 바뀌어도 수정 시각은 갱신한다
		LocalDateTime now = LocalDateTime.now();
		postRepository.touch(postId, now);
		return PostUpdateResponse.of(post, now);
	}

	/**
	 * 구인구직 목록. 게시 중(OPEN)인 글만 보여 주고, 카드마다 필요기술·보유기술을 붙인다.
	 *
	 * @param memberId 로그인한 회원. 로그인하지 않았으면 null이고 favorited는 모두 false다
	 */
	public PostPageResponse<JobSummaryResponse> search(JobSearchRequest request, Long memberId) {
		boolean allCategories = request.categoryIds().isEmpty();
		List<Long> categoryIds = allCategories ? List.of()
			: categoryService.findFilterIds(request.categoryIds(), CategoryDomain.JOB);
		// 전국(NATIONWIDE)은 지역 제한 없음이라, 하나라도 고르면 지역 조건을 걸지 않는다
		boolean allRegions = request.regions().isEmpty() || request.regions().contains(Region.NATIONWIDE);
		Page<JobSummaryResponse> page = postRepository.searchJobs(request.jobType().getPostType(),
			PostContentService.likePattern(request.keyword()), allCategories, categoryIds, allRegions,
			request.regions(), request.jobConditions().isEmpty(), request.jobConditions(),
			PageRequest.of(request.page() - 1, request.size()));

		List<Long> postIds = page.getContent().stream().map(JobSummaryResponse::postId).toList();
		// 카드마다 따로 찾지 않고 한 페이지 글의 기술을 한 번에 가져온다
		Map<Long, List<String>> skills = postIds.isEmpty() ? Map.of()
			: postJobQualificationRepository
				.findByPostIdInAndQualTypeOrderByPostIdAscSortOrderAsc(postIds, QualificationType.SKILL).stream()
				.collect(Collectors.groupingBy(PostJobQualification::getPostId,
					Collectors.mapping(PostJobQualification::getContent, Collectors.toList())));
		Set<Long> favoritePostIds = memberId == null || postIds.isEmpty() ? Set.of()
			: Set.copyOf(favoriteRepository.findPostIds(memberId, postIds));
		Map<Long, String> logoUrls = findLogoUrls(page.getContent().stream()
			.map(JobSummaryResponse::companyId).filter(Objects::nonNull).distinct().toList());
		// 구직 글은 업체가 없어 companyId가 null이다 (불변 Map은 null 키로 찾으면 예외가 난다)
		return PostPageResponse.of(page.map(card -> card.with(
			card.companyId() == null ? null : logoUrls.get(card.companyId()),
			skills.getOrDefault(card.postId(), List.of()), favoritePostIds.contains(card.postId()))));
	}

	/** 카드마다 업체를 따로 찾지 않고 한 페이지 업체들의 로고 주소를 한 번에 만든다 (업체 1번 + 파일 1번 조회) */
	private Map<Long, String> findLogoUrls(List<Long> companyIds) {
		if (companyIds.isEmpty()) {
			return Map.of();
		}
		Map<Long, Long> logoFileIds = companyRepository.findAllById(companyIds).stream()
			.filter(company -> company.getLogoFileId() != null)
			.collect(Collectors.toMap(Company::getCompanyId, Company::getLogoFileId));
		Map<Long, File> files = fileService.findFiles(List.copyOf(logoFileIds.values())).stream()
			.collect(Collectors.toMap(File::getFileId, Function.identity()));
		return logoFileIds.entrySet().stream()
			.filter(entry -> files.containsKey(entry.getValue()))
			.collect(Collectors.toMap(Map.Entry::getKey,
				entry -> fileService.viewUrl(files.get(entry.getValue()).getStorageKey())));
	}

	/**
	 * 구인구직 상세. 마감된 글도 볼 수 있다. 없거나 숨김·삭제된 글, 구인구직이 아닌 글은 404 POST_NOT_FOUND.
	 *
	 * @param memberId 로그인한 회원. 로그인하지 않았으면 null이고 isMine·favorited는 false다
	 */
	public JobDetailResponse getDetail(Long postId, Long memberId) {
		Post post = postRepository.findById(postId)
			.filter(found -> found.getDeletedAt() == null && found.getVisibility() == PostVisibility.VISIBLE)
			.filter(found -> JobType.from(found.getPostType()) != null)
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
		PostJob detail = postJobRepository.findById(postId)
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
		Member writer = memberRepository.findById(post.getMemberId())
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
		Company company = post.getCompanyId() == null ? null
			: companyRepository.findById(post.getCompanyId()).orElse(null);
		PostWriterResponse writerResponse = company == null ? PostWriterResponse.withoutCompany(post)
			: PostWriterResponse.of(post, company);

		Map<QualificationType, List<String>> qualifications = postJobQualificationRepository
			.findByPostIdOrderByPostJobQualificationIdAsc(postId).stream()
			.collect(Collectors.groupingBy(PostJobQualification::getQualType,
				Collectors.mapping(PostJobQualification::getContent, Collectors.toList())));

		boolean isMine = post.getMemberId().equals(memberId);
		PostContactResponse contact = PostContactResponse.of(post, writer, company, post.isContactPublic() || isMine);
		boolean favorited = memberId != null && favoriteRepository.existsByMemberIdAndPostId(memberId, postId);
		return JobDetailResponse.of(post, detail, qualifications.getOrDefault(QualificationType.SKILL, List.of()),
			qualifications.getOrDefault(QualificationType.CERTIFICATE, List.of()), postContentService.read(postId),
			isMine, favorited, writerResponse, contact);
	}
}
