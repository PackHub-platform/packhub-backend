package com.example.packhub.domain.post.service;

import com.example.packhub.domain.category.entity.Category;
import com.example.packhub.domain.category.service.CategoryService;
import com.example.packhub.domain.company.dto.CertificationTypeResponse;
import com.example.packhub.domain.file.entity.File;
import com.example.packhub.domain.file.entity.FilePurpose;
import com.example.packhub.domain.file.service.FileService;
import com.example.packhub.domain.file.service.FileUsageValidator;
import com.example.packhub.domain.filter.dto.JobConditionResponse;
import com.example.packhub.domain.filter.dto.ProductionConditionResponse;
import com.example.packhub.domain.filter.dto.RegionResponse;
import com.example.packhub.domain.filter.dto.TradeConditionResponse;
import com.example.packhub.domain.post.dto.PostAttachmentResponse;
import com.example.packhub.domain.post.dto.PostCategoryResponse;
import com.example.packhub.domain.post.dto.PostContentRequest;
import com.example.packhub.domain.post.dto.PostContents;
import com.example.packhub.domain.post.entity.AttachType;
import com.example.packhub.domain.post.entity.PostAttachment;
import com.example.packhub.domain.post.entity.PostCategory;
import com.example.packhub.domain.post.entity.PostCertification;
import com.example.packhub.domain.post.entity.PostJobCondition;
import com.example.packhub.domain.post.entity.PostProductionCondition;
import com.example.packhub.domain.post.entity.PostRegion;
import com.example.packhub.domain.post.entity.PostTradeCondition;
import com.example.packhub.domain.post.repository.PostAttachmentRepository;
import com.example.packhub.domain.post.repository.PostCategoryRepository;
import com.example.packhub.domain.post.repository.PostCertificationRepository;
import com.example.packhub.domain.post.repository.PostJobConditionRepository;
import com.example.packhub.domain.post.repository.PostProductionConditionRepository;
import com.example.packhub.domain.post.repository.PostRegionRepository;
import com.example.packhub.domain.post.repository.PostTradeConditionRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 게시판(의뢰·외주·구인구직·중고장터)이 똑같이 쓰는 부분: 카테고리, 필터(지역·조건·인증), 첨부.
 * 게시판마다 쓰는 필터가 다른 건 PostContentRequest의 기본값으로 처리한다 (쓰지 않는 필터는 빈 목록이라 저장할 게 없음).
 * 게시판마다 다른 건 전용 테이블(PostRequest, PostOutsourcing 등)뿐이라, 그것만 각 게시판 서비스가 다루고
 * 나머지는 여기 하나로 모은다. 그래서 첨부 규칙 같은 걸 고칠 때 이 파일 한 곳만 고치면 된다.
 *
 * 쓰는 순서: validate(저장 전 검사) → save(등록) 또는 replace(수정) → read(상세).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostContentService {

	/** 게시글 첨부로 받을 수 있는 파일 용도 */
	private static final Set<FilePurpose> ATTACHMENT_PURPOSES = Set.of(FilePurpose.POST_IMAGE, FilePurpose.POST_DOCUMENT);

	private final PostAttachmentRepository postAttachmentRepository;
	private final PostCategoryRepository postCategoryRepository;
	private final PostRegionRepository postRegionRepository;
	private final PostProductionConditionRepository postProductionConditionRepository;
	private final PostCertificationRepository postCertificationRepository;
	private final PostTradeConditionRepository postTradeConditionRepository;
	private final PostJobConditionRepository postJobConditionRepository;
	private final CategoryService categoryService;
	private final FileUsageValidator fileUsageValidator;
	private final FileService fileService;

	/**
	 * 저장하기 전에 검사한다. 고를 수 없는 카테고리면 400 INVALID_CATEGORY, 같은 파일을 두 번 넣으면 400 INVALID_INPUT,
	 * 본인이 게시글 용도로 올린 파일이 아니면 파일 검사 쪽 오류.
	 *
	 * @return 파일마다 사진·문서 중 어느 용도로 올렸는지. save·replace에 그대로 넘긴다
	 */
	public Map<Long, FilePurpose> validate(Long memberId, PostContentRequest request) {
		categoryService.validateSelectable(request.categoryIds(), request.categoryDomain());
		List<Long> fileIds = request.fileIds();
		if (new HashSet<>(fileIds).size() != fileIds.size()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
		return fileUsageValidator.validateAnyOf(memberId, ATTACHMENT_PURPOSES, fileIds);
	}

	/** 등록. Post를 먼저 저장해서 받은 postId로 카테고리·필터·첨부를 저장한다 */
	@Transactional
	public void save(Long postId, PostContentRequest request, Map<Long, FilePurpose> filePurposes) {
		postCategoryRepository.saveAll(request.categoryIds().stream()
			.distinct()
			.map(categoryId -> PostCategory.of(postId, categoryId))
			.toList());
		// 필터 값은 받은 순서대로 저장한다. 같은 값을 두 번 보내면 한 번만 저장한다
		postRegionRepository.saveAll(request.regions().stream().distinct()
			.map(region -> PostRegion.of(postId, region)).toList());
		postProductionConditionRepository.saveAll(request.productionConditions().stream().distinct()
			.map(condition -> PostProductionCondition.of(postId, condition)).toList());
		postCertificationRepository.saveAll(request.certTypes().stream().distinct()
			.map(certType -> PostCertification.of(postId, certType)).toList());
		postTradeConditionRepository.saveAll(request.tradeConditions().stream().distinct()
			.map(condition -> PostTradeCondition.of(postId, condition)).toList());
		postJobConditionRepository.saveAll(request.jobConditions().stream().distinct()
			.map(condition -> PostJobCondition.of(postId, condition)).toList());
		// 첨부 순서는 받은 목록의 순서(1부터), 종류는 업로드 용도로 정한다
		List<Long> fileIds = request.fileIds();
		postAttachmentRepository.saveAll(IntStream.range(0, fileIds.size())
			.mapToObj(i -> {
				Long fileId = fileIds.get(i);
				AttachType type = filePurposes.get(fileId) == FilePurpose.POST_IMAGE ? AttachType.IMAGE : AttachType.DOCUMENT;
				return PostAttachment.of(postId, fileId, type, i + 1);
			})
			.toList());
	}

	/** 수정. 기존 행을 모두 지우고 받은 값으로 다시 저장한다 (보내지 않은 값은 지워진다) */
	@Transactional
	public void replace(Long postId, PostContentRequest request, Map<Long, FilePurpose> filePurposes) {
		postCategoryRepository.deleteByPostId(postId);
		postRegionRepository.deleteByPostId(postId);
		postProductionConditionRepository.deleteByPostId(postId);
		postCertificationRepository.deleteByPostId(postId);
		postTradeConditionRepository.deleteByPostId(postId);
		postJobConditionRepository.deleteByPostId(postId);
		postAttachmentRepository.deleteByPostId(postId);
		save(postId, request, filePurposes);
	}

	/** 상세. 카테고리·필터·첨부를 화면에 보여 줄 모양으로 읽는다 */
	public PostContents read(Long postId) {
		List<RegionResponse> regions = postRegionRepository.findByPostIdOrderByPostRegionIdAsc(postId).stream()
			.map(row -> RegionResponse.from(row.getRegion()))
			.toList();
		List<ProductionConditionResponse> conditions = postProductionConditionRepository
			.findByPostIdOrderByPostProductionConditionIdAsc(postId).stream()
			.map(row -> ProductionConditionResponse.from(row.getProductionCondition()))
			.toList();
		List<CertificationTypeResponse> certifications = postCertificationRepository
			.findByPostIdOrderByPostCertificationIdAsc(postId).stream()
			.map(row -> CertificationTypeResponse.from(row.getCertType()))
			.toList();
		List<TradeConditionResponse> tradeConditions = postTradeConditionRepository
			.findByPostIdOrderByPostTradeConditionIdAsc(postId).stream()
			.map(row -> TradeConditionResponse.from(row.getTradeCondition()))
			.toList();
		List<JobConditionResponse> jobConditions = postJobConditionRepository
			.findByPostIdOrderByPostJobConditionIdAsc(postId).stream()
			.map(row -> JobConditionResponse.from(row.getJobCondition()))
			.toList();
		return new PostContents(findCategories(postId), regions, conditions, certifications, tradeConditions,
			jobConditions, toAttachments(postId));
	}

	/** 검색어의 %, _를 글자 그대로 찾도록 '!'로 이스케이프하고 앞뒤에 %를 붙인다. 검색어가 없으면 null */
	public static String likePattern(String keyword) {
		if (keyword == null) {
			return null;
		}
		return "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
	}

	/** 글이 고른 소분류와 그 대분류 이름. 등록할 때 보낸 순서대로다 */
	private List<PostCategoryResponse> findCategories(Long postId) {
		List<Long> categoryIds = postCategoryRepository.findByPostIdOrderByPostCategoryIdAsc(postId).stream()
			.map(PostCategory::getCategoryId)
			.toList();
		Map<Long, Category> categories = categoryService.findAll(categoryIds).stream()
			.collect(Collectors.toMap(Category::getCategoryId, Function.identity()));
		Map<Long, Category> parents = categoryService.findAll(categories.values().stream()
				.map(Category::getParentId)
				.filter(Objects::nonNull)
				.distinct()
				.toList()).stream()
			.collect(Collectors.toMap(Category::getCategoryId, Function.identity()));
		return categoryIds.stream()
			.map(categories::get)
			.filter(Objects::nonNull)
			.map(category -> new PostCategoryResponse(category.getCategoryId(), category.getName(),
				category.getParentId(),
				Optional.ofNullable(parents.get(category.getParentId())).map(Category::getName).orElse(null)))
			.toList();
	}

	/** 첨부를 화면 순서대로. 지워진 파일은 빼고, 파일마다 유효 시간이 있는 조회 주소를 붙인다 */
	private List<PostAttachmentResponse> toAttachments(Long postId) {
		List<PostAttachment> attachments = postAttachmentRepository.findByPostIdOrderBySortOrderAsc(postId);
		Map<Long, File> files = fileService.findFiles(attachments.stream().map(PostAttachment::getFileId).toList())
			.stream().collect(Collectors.toMap(File::getFileId, Function.identity()));
		return attachments.stream()
			.filter(attachment -> files.containsKey(attachment.getFileId()))
			.map(attachment -> {
				File file = files.get(attachment.getFileId());
				return PostAttachmentResponse.of(file, attachment.getAttachType(), fileService.viewUrl(file.getStorageKey()));
			})
			.toList();
	}
}
