package com.example.packhub.domain.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.company.repository.CompanyRepository;
import com.example.packhub.domain.file.entity.File;
import com.example.packhub.domain.file.entity.FilePurpose;
import com.example.packhub.domain.file.repository.FileRepository;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostCategory;
import com.example.packhub.domain.post.entity.PostOutsourcing;
import com.example.packhub.domain.post.entity.PostStatus;
import com.example.packhub.domain.post.entity.PostType;
import com.example.packhub.domain.post.repository.PostAttachmentRepository;
import com.example.packhub.domain.post.repository.PostCategoryRepository;
import com.example.packhub.domain.post.repository.PostCertificationRepository;
import com.example.packhub.domain.post.repository.PostOutsourcingRepository;
import com.example.packhub.domain.post.repository.PostProductionConditionRepository;
import com.example.packhub.domain.post.repository.PostRegionRepository;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.global.security.jwt.JwtProvider;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 외주 API (8-1 목록, 8-2 상세, 8-3 등록, 수정).
 * 카테고리·필터·첨부 저장은 의뢰와 같은 PostContentService를 써서 의뢰 테스트에서 자세히 확인하고,
 * 여기서는 외주 전용 칸, 권한, 다른 게시판 글과 섞이지 않는지를 본다.
 * 요청이 실제로 커밋되므로 테스트마다 데이터를 직접 지운다. 분류(Category)는 기초 데이터라 지우지 않는다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OutsourcingApiTest {

	/** 기초 데이터: 100 = 대분류 "연포장·파우치", 105 = 그 아래 소분류, 201 = 다른 대분류(200)의 소분류 */
	private static final long PARENT_CATEGORY = 100L;
	private static final long SUB_CATEGORY = 105L;
	private static final long OTHER_PARENT_SUB_CATEGORY = 201L;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private PostRepository postRepository;

	@Autowired
	private PostOutsourcingRepository postOutsourcingRepository;

	@Autowired
	private PostAttachmentRepository postAttachmentRepository;

	@Autowired
	private PostCategoryRepository postCategoryRepository;

	@Autowired
	private PostRegionRepository postRegionRepository;

	@Autowired
	private PostProductionConditionRepository postProductionConditionRepository;

	@Autowired
	private PostCertificationRepository postCertificationRepository;

	@Autowired
	private CompanyRepository companyRepository;

	@Autowired
	private FileRepository fileRepository;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private JwtProvider jwtProvider;

	/** 업체를 등록한 기업회원 */
	private Long owner;
	private Long ownerCompanyId;
	/** 업체를 등록한 다른 기업회원 */
	private Long other;
	/** 업체를 아직 등록하지 않은 기업회원 */
	private Long companyWithoutCompany;
	private Long general;

	@BeforeEach
	void setUp() {
		owner = saveMember("os-owner@test.com", "010-9400-0001", MemberType.COMPANY);
		other = saveMember("os-other@test.com", "010-9400-0002", MemberType.COMPANY);
		companyWithoutCompany = saveMember("os-nocompany@test.com", "010-9400-0003", MemberType.COMPANY);
		general = saveMember("os-general@test.com", "010-9400-0004", MemberType.GENERAL);
		ownerCompanyId = saveCompany(owner, "팩허브 패키징");
		saveCompany(other, "다른 가공소");
	}

	@AfterEach
	void cleanUp() {
		postAttachmentRepository.deleteAllInBatch();
		postCategoryRepository.deleteAllInBatch();
		postRegionRepository.deleteAllInBatch();
		postProductionConditionRepository.deleteAllInBatch();
		postCertificationRepository.deleteAllInBatch();
		postOutsourcingRepository.deleteAllInBatch();
		postRepository.deleteAllInBatch();
		companyRepository.deleteAllInBatch();
		fileRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	// ---------- 등록 (8-3) ----------

	@Test
	void 등록하면_공통정보와_외주정보와_카테고리_필터_첨부가_같은_postId로_저장되고_바로_게시된다() throws Exception {
		Long image = saveFile(owner, FilePurpose.POST_IMAGE, "image/png");
		Long document = saveFile(owner, FilePurpose.POST_DOCUMENT, "application/pdf");

		String body = body("식품포장지 PET/PE 드라이 라미네이팅 외주", SUB_CATEGORY, "[" + document + ", " + image + "]")
			.replace("\"regions\": []", "\"regions\": [\"GYEONGGI_NORTH\", \"SEOUL_NORTH\"]");
		Long postId = createdId(create(owner, body)
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.status").value("OPEN")));

		Post post = postRepository.findById(postId).orElseThrow();
		assertThat(post.getPostType()).isEqualTo(PostType.OUTSOURCING);
		assertThat(post.getMemberId()).isEqualTo(owner);
		assertThat(post.getCompanyId()).isEqualTo(ownerCompanyId);

		PostOutsourcing detail = postOutsourcingRepository.findById(postId).orElseThrow();
		assertThat(detail.getRequiredProcess()).isEqualTo("드라이 라미네이팅");
		assertThat(detail.getFabricWidth()).isEqualTo("1,000mm");
		assertThat(detail.getUnitPriceText()).isEqualTo("협의");
		assertThat(detail.getDesiredDeliveryDate()).isEqualTo(LocalDate.now().plusDays(30));
		assertThat(detail.getWorkStartDate()).isEqualTo(LocalDate.now().plusDays(10));
		assertThat(detail.getMaterialReadyDate()).isEqualTo(LocalDate.now().plusDays(5));

		assertThat(postCategoryRepository.findByPostIdOrderByPostCategoryIdAsc(postId))
			.extracting(PostCategory::getCategoryId).containsExactly(SUB_CATEGORY);
		assertThat(postRegionRepository.findByPostIdOrderByPostRegionIdAsc(postId)).hasSize(2);
		assertThat(postAttachmentRepository.findByPostIdOrderBySortOrderAsc(postId)).hasSize(2);
	}

	@Test
	void 첨부와_필터_말고_빈_칸이_있으면_칸별_사유와_함께_400이다() throws Exception {
		String body = body("외주", SUB_CATEGORY, "[]")
			.replace("\"requiredProcess\": \"드라이 라미네이팅\",", "")
			.replace("\"grade1\": \"경기 파주\"", "\"grade1\": \"\"");

		create(owner, body)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
			.andExpect(jsonPath("$.error.fieldErrors[*].field").value(containsInAnyOrder("requiredProcess", "grade1")));
		assertThat(postRepository.count()).isZero();
	}

	@Test
	void 작업예정이_오늘보다_앞이면_400이고_오늘은_된다() throws Exception {
		String tenDaysLater = LocalDate.now().plusDays(10).toString();

		create(owner, body("외주", SUB_CATEGORY, "[]").replace(tenDaysLater, LocalDate.now().minusDays(1).toString()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("workStartDate"));

		create(owner, body("외주", SUB_CATEGORY, "[]").replace(tenDaysLater, LocalDate.now().toString()))
			.andExpect(status().isCreated());
	}

	@Test
	void 로그인하지_않으면_401이다() throws Exception {
		mockMvc.perform(post("/api/v1/outsourcings")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("외주", SUB_CATEGORY, "[]")))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void 일반회원이면_403_COMPANY_MEMBER_REQUIRED다() throws Exception {
		create(general, body("외주", SUB_CATEGORY, "[]"))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("COMPANY_MEMBER_REQUIRED"));
	}

	@Test
	void 업체를_등록하지_않은_기업회원이면_403_COMPANY_REGISTRATION_REQUIRED다() throws Exception {
		create(companyWithoutCompany, body("외주", SUB_CATEGORY, "[]"))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("COMPANY_REGISTRATION_REQUIRED"));
		assertThat(postRepository.count()).isZero();
	}

	@Test
	void 대분류_카테고리면_400_INVALID_CATEGORY다() throws Exception {
		create(owner, body("외주", PARENT_CATEGORY, "[]"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_CATEGORY"));
	}

	// ---------- 목록 (8-1) ----------

	@Test
	void 목록에는_게시_중인_외주만_나오고_의뢰나_마감한_외주는_나오지_않는다() throws Exception {
		Long open = createdId(create(owner, body("게시 중 외주", SUB_CATEGORY, "[]")));
		Long closed = createdId(create(owner, body("마감한 외주", SUB_CATEGORY, "[]")));
		close(closed);
		saveRequestPost(owner);

		mockMvc.perform(get("/api/v1/outsourcings"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(open.intValue())))
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].companyId").value(ownerCompanyId))
			.andExpect(jsonPath("$.data.content[0].companyName").value("팩허브 패키징"))
			.andExpect(jsonPath("$.data.content[0].requiredProcess").value("드라이 라미네이팅"))
			.andExpect(jsonPath("$.data.content[0].fabricWidth").value("1,000mm"))
			.andExpect(jsonPath("$.data.content[0].workQuantity").value("8롤 · 약 12,000m"))
			.andExpect(jsonPath("$.data.content[0].desiredDeliveryDate").value(LocalDate.now().plusDays(30).toString()))
			.andExpect(jsonPath("$.data.content[0].favorited").value(false));
	}

	@Test
	void 검색어_카테고리_지역으로_거른다() throws Exception {
		Long laminating = createdId(create(owner, body("PET 라미네이팅 외주", SUB_CATEGORY, "[]")
			.replace("\"regions\": []", "\"regions\": [\"GYEONGGI_NORTH\"]")));
		Long slitting = createdId(create(other, body("슬리팅 외주", OTHER_PARENT_SUB_CATEGORY, "[]")));

		mockMvc.perform(get("/api/v1/outsourcings").param("keyword", "라미네이팅"))
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(laminating.intValue())));
		// 업체명으로도 찾는다
		mockMvc.perform(get("/api/v1/outsourcings").param("keyword", "가공소"))
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(slitting.intValue())));
		// 대분류를 보내면 그 아래 소분류 글이 나온다
		mockMvc.perform(get("/api/v1/outsourcings").param("categoryIds", String.valueOf(PARENT_CATEGORY)))
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(laminating.intValue())));
		mockMvc.perform(get("/api/v1/outsourcings").param("regions", "GYEONGGI_NORTH"))
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(laminating.intValue())));
	}

	@Test
	void 납기_임박순은_납기예정이_가까운_외주가_먼저다() throws Exception {
		Long later = createdId(create(owner, body("늦은 납기", SUB_CATEGORY, "[]")));
		Long sooner = createdId(create(owner, body("빠른 납기", SUB_CATEGORY, "[]")
			.replace(LocalDate.now().plusDays(30).toString(), LocalDate.now().plusDays(20).toString())));

		mockMvc.perform(get("/api/v1/outsourcings").param("sort", "DELIVERY_ASC"))
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(sooner.intValue(), later.intValue())));
	}

	// ---------- 상세 (8-2) ----------

	@Test
	void 상세에는_외주_칸과_작성_업체와_담당자와_카테고리가_나온다() throws Exception {
		Long postId = createdId(create(owner, body("식품포장지 외주", SUB_CATEGORY, "[]")));

		mockMvc.perform(get("/api/v1/outsourcings/{postId}", postId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.title").value("식품포장지 외주"))
			.andExpect(jsonPath("$.data.status").value("OPEN"))
			.andExpect(jsonPath("$.data.isMine").value(false))
			.andExpect(jsonPath("$.data.writer.companyId").value(ownerCompanyId))
			.andExpect(jsonPath("$.data.writer.name").value("팩허브 패키징"))
			.andExpect(jsonPath("$.data.contact.isPublic").value(true))
			.andExpect(jsonPath("$.data.contact.phone").value("010-9400-0001"))
			// 연락시간은 업체 등록 때 넣은 영업시간이다
			.andExpect(jsonPath("$.data.contact.hours").value("09:00 - 18:00"))
			.andExpect(jsonPath("$.data.categories[0].categoryId").value(SUB_CATEGORY))
			.andExpect(jsonPath("$.data.categories[0].parentId").value(PARENT_CATEGORY))
			.andExpect(jsonPath("$.data.workTarget").value("식품 포장 필름"))
			.andExpect(jsonPath("$.data.grade1").value("경기 파주"))
			.andExpect(jsonPath("$.data.materialOrigin").value("파주 · 고양 · 김포"))
			.andExpect(jsonPath("$.data.workStartDate").value(LocalDate.now().plusDays(10).toString()))
			.andExpect(jsonPath("$.data.attachments").isEmpty());

		mockMvc.perform(get("/api/v1/outsourcings/{postId}", postId).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
			.andExpect(jsonPath("$.data.isMine").value(true));
	}

	@Test
	void 개인정보_공개를_끈_외주는_본인이_아니면_담당자_정보가_없다() throws Exception {
		Long postId = createdId(create(owner, body("외주", SUB_CATEGORY, "[]")
			.replace("\"isContactPublic\": true", "\"isContactPublic\": false")));

		mockMvc.perform(get("/api/v1/outsourcings/{postId}", postId))
			.andExpect(jsonPath("$.data.contact.isPublic").value(false))
			.andExpect(jsonPath("$.data.contact.phone").doesNotExist());
		mockMvc.perform(get("/api/v1/outsourcings/{postId}", postId).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
			.andExpect(jsonPath("$.data.contact.phone").value("010-9400-0001"));
	}

	@Test
	void 의뢰_글_번호로_외주_상세를_찾으면_404다() throws Exception {
		Long requestPostId = saveRequestPost(owner);

		mockMvc.perform(get("/api/v1/outsourcings/{postId}", requestPostId))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("POST_NOT_FOUND"));
	}

	// ---------- 수정 ----------

	@Test
	void 수정하면_외주_칸과_카테고리가_보낸_값으로_바뀐다() throws Exception {
		Long postId = createdId(create(owner, body("처음 제목", SUB_CATEGORY, "[]")));

		update(owner, postId, body("바꾼 제목", OTHER_PARENT_SUB_CATEGORY, "[]")
			.replace("드라이 라미네이팅", "슬리팅"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.postId").value(postId));

		assertThat(postRepository.findById(postId).orElseThrow().getTitle()).isEqualTo("바꾼 제목");
		assertThat(postOutsourcingRepository.findById(postId).orElseThrow().getRequiredProcess()).isEqualTo("슬리팅");
		assertThat(postCategoryRepository.findByPostIdOrderByPostCategoryIdAsc(postId))
			.extracting(PostCategory::getCategoryId).containsExactly(OTHER_PARENT_SUB_CATEGORY);
	}

	@Test
	void 남의_외주를_수정하면_403이다() throws Exception {
		Long postId = createdId(create(owner, body("외주", SUB_CATEGORY, "[]")));

		update(other, postId, body("바꾼 제목", SUB_CATEGORY, "[]"))
			.andExpect(status().isForbidden());
	}

	@Test
	void 마감한_외주는_수정할_수_없다() throws Exception {
		Long postId = createdId(create(owner, body("외주", SUB_CATEGORY, "[]")));
		close(postId);

		update(owner, postId, body("바꾼 제목", SUB_CATEGORY, "[]"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("POST_ALREADY_CLOSED"));
	}

	@Test
	void 의뢰_글을_외주_수정_API로_고치면_404다() throws Exception {
		Long requestPostId = saveRequestPost(owner);

		update(owner, requestPostId, body("바꾼 제목", SUB_CATEGORY, "[]"))
			.andExpect(status().isNotFound());
	}

	// ---------- 도우미 ----------

	private ResultActions create(long memberId, String body) throws Exception {
		return mockMvc.perform(post("/api/v1/outsourcings")
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private ResultActions update(long memberId, long postId, String body) throws Exception {
		return mockMvc.perform(put("/api/v1/outsourcings/{postId}", postId)
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private Long createdId(ResultActions result) throws Exception {
		String json = result.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(json, "$.data.postId")).longValue();
	}

	/** 피그마 8-2 예시 값. 날짜는 납기예정 +30일, 작업예정 +10일, 자재준비 +5일 */
	private String body(String title, long categoryId, String fileIds) {
		return """
			{
			  "categoryIds": [%d],
			  "title": "%s",
			  "content": "상세정보",
			  "isContactPublic": true,
			  "desiredDeliveryDate": "%s",
			  "workStartDate": "%s",
			  "materialReadyDate": "%s",
			  "materialOrigin": "파주 · 고양 · 김포",
			  "materialTransport": "발주사 차량 입고",
			  "productPickup": "발주사 차량 회수",
			  "workTarget": "식품 포장 필름",
			  "requiredProcess": "드라이 라미네이팅",
			  "grade1": "경기 파주",
			  "grade2": "1회 일괄 납품",
			  "fabricWidth": "1,000mm",
			  "workQuantity": "8롤 · 약 12,000m",
			  "suppliedMaterial": "PET 12u, PE 80u",
			  "finishedForm": "롤",
			  "unitPriceText": "협의",
			  "fileIds": %s,
			  "regions": [],
			  "productionConditions": [],
			  "certTypes": []
			}
			""".formatted(categoryId, title, LocalDate.now().plusDays(30), LocalDate.now().plusDays(10),
			LocalDate.now().plusDays(5), fileIds);
	}

	/** 같은 Post 표에 있는 다른 게시판 글. 외주 API에 섞이지 않는지 볼 때 쓴다 */
	private Long saveRequestPost(Long memberId) {
		return postRepository.save(Post.builder()
			.memberId(memberId)
			.companyId(ownerCompanyId)
			.postType(PostType.REQUEST)
			.title("의뢰 글")
			.content("내용")
			.isContactPublic(true)
			.build()).getPostId();
	}

	private void close(Long postId) {
		Post post = postRepository.findById(postId).orElseThrow();
		post.changeStatus(PostStatus.CLOSED, LocalDateTime.now());
		postRepository.save(post);
	}

	private String bearer(long memberId) {
		return "Bearer " + jwtProvider.createAccessToken(memberId, "USER");
	}

	private Long saveMember(String email, String phone, MemberType memberType) {
		return memberRepository.save(Member.signUp(email, "{noop}password", "테스트", phone, memberType)).getMemberId();
	}

	private Long saveCompany(Long memberId, String name) {
		return companyRepository.save(Company.builder()
			.memberId(memberId)
			.name(name)
			.industry("라미네이팅")
			.products("필름")
			.businessHours("09:00 - 18:00")
			.contactPhone("02-1234-5678")
			.address("경기 파주시 1")
			.representativeName("홍길동")
			.foundedDate(LocalDate.of(2015, 3, 2))
			.employeeCount(12)
			.description("설명")
			.build()).getCompanyId();
	}

	private Long saveFile(Long uploaderId, FilePurpose purpose, String contentType) {
		String extension = contentType.substring(contentType.indexOf('/') + 1);
		String storageKey = purpose.getFolder() + "/" + uploaderId + "/" + UUID.randomUUID() + "." + extension;
		return fileRepository.save(File.register(uploaderId, "원본." + extension, storageKey, contentType, 1024))
			.getFileId();
	}
}
