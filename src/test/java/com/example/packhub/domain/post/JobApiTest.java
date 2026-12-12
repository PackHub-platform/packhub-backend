package com.example.packhub.domain.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.company.repository.CompanyRepository;
import com.example.packhub.domain.file.entity.File;
import com.example.packhub.domain.file.repository.FileRepository;
import com.example.packhub.domain.filter.entity.JobCondition;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostStatus;
import com.example.packhub.domain.post.entity.PostJob;
import com.example.packhub.domain.post.entity.PostJobCondition;
import com.example.packhub.domain.post.entity.PostJobQualification;
import com.example.packhub.domain.post.entity.PostType;
import com.example.packhub.domain.post.repository.PostAttachmentRepository;
import com.example.packhub.domain.post.repository.PostCategoryRepository;
import com.example.packhub.domain.post.repository.PostCertificationRepository;
import com.example.packhub.domain.post.repository.PostProductionConditionRepository;
import com.example.packhub.domain.post.repository.PostRegionRepository;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.domain.post.repository.PostJobConditionRepository;
import com.example.packhub.domain.post.repository.PostJobQualificationRepository;
import com.example.packhub.domain.post.repository.PostJobRepository;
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
 * 구인구직 API (6-1 목록, 6-2·6-3 상세, 6-4·6-5 등록, 수정).
 * 카테고리·필터·첨부 저장 규칙은 의뢰 테스트에서 자세히 보고, 여기서는 구인구직만의 규칙
 * (구인은 업체 회원만·구직은 누구나, 직무 분류, 구인·구직 구분, 기술·자격, 모집중만 노출)을 본다.
 * 요청이 실제로 커밋되므로 테스트마다 데이터를 직접 지운다. 분류(Category)는 기초 데이터라 지우지 않는다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, RequestQueryApiTest.FakeS3Config.class})
class JobApiTest {

	/** 직무 분류 기초 데이터: 20200 = 대분류 "인쇄", 20201 = 그 아래 "그라비아 인쇄", 20101 = "동판·제판"의 "그라비아 동판 조각" */
	private static final long JOB_PARENT = 20200L;
	private static final long JOB_SUB = 20201L;
	private static final long OTHER_JOB_SUB = 20101L;
	/** 중고거래 분류(TRADE). 구인구직에서는 고를 수 없다 */
	private static final long TRADE_SUB = 10311L;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private PostRepository postRepository;

	@Autowired
	private PostJobRepository postJobRepository;

	@Autowired
	private PostJobConditionRepository postJobConditionRepository;

	@Autowired
	private PostJobQualificationRepository postJobQualificationRepository;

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
	/** 업체가 없는 기업회원 */
	private Long companyMemberWithoutCompany;
	private Long general;

	@BeforeEach
	void setUp() {
		owner = saveMember("job-owner@test.com", "010-9600-0001", MemberType.COMPANY);
		companyMemberWithoutCompany = saveMember("job-nocompany@test.com", "010-9600-0003", MemberType.COMPANY);
		general = saveMember("job-general@test.com", "010-9600-0002", MemberType.GENERAL);
		ownerCompanyId = saveCompany(owner);
	}

	@AfterEach
	void cleanUp() {
		postAttachmentRepository.deleteAllInBatch();
		postCategoryRepository.deleteAllInBatch();
		postRegionRepository.deleteAllInBatch();
		postProductionConditionRepository.deleteAllInBatch();
		postCertificationRepository.deleteAllInBatch();
		postJobConditionRepository.deleteAllInBatch();
		postJobQualificationRepository.deleteAllInBatch();
		postJobRepository.deleteAllInBatch();
		postRepository.deleteAllInBatch();
		companyRepository.deleteAllInBatch();
		fileRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	// ---------- 선택지 ----------

	@Test
	void 추가조건_목록은_로그인_없이_문서_순서대로_나온다() throws Exception {
		mockMvc.perform(get("/api/v1/job-conditions"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(JobCondition.values().length))
			.andExpect(jsonPath("$.data[0].code").value("FULL_TIME"))
			.andExpect(jsonPath("$.data[0].label").value("정규직"));
	}

	@Test
	void 직무_분류는_domain_JOB으로_조회된다() throws Exception {
		mockMvc.perform(get("/api/v1/categories").param("domain", "JOB"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].categoryId").value(20100));
	}

	// ---------- 등록 ----------

	@Test
	void 업체를_등록한_기업회원이_구인을_쓰면_업체가_붙고_기술_자격_조건이_저장된다() throws Exception {
		String body = body("OFFER", "그라비아 인쇄 경력자 구인", JOB_SUB)
			.replace("\"jobConditions\": []", "\"jobConditions\": [\"FULL_TIME\", \"DORMITORY\", \"FULL_TIME\"]");
		Long postId = createdId(create(owner, body)
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.status").value("OPEN")));

		Post post = postRepository.findById(postId).orElseThrow();
		assertThat(post.getPostType()).isEqualTo(PostType.JOB_OFFER);
		assertThat(post.getCompanyId()).isEqualTo(ownerCompanyId);
		PostJob detail = postJobRepository.findById(postId).orElseThrow();
		assertThat(detail.getCareerText()).isEqualTo("7년");
		assertThat(detail.getEmploymentType()).isEqualTo("정규직");
		assertThat(postJobQualificationRepository.findByPostIdOrderByPostJobQualificationIdAsc(postId))
			.extracting(PostJobQualification::getContent)
			.containsExactly("인쇄기 운전 · 조색", "원단 교체 · 품질 확인", "지게차 운전 자격");
		// 같은 값은 한 번만, 보낸 순서대로
		assertThat(postJobConditionRepository.findByPostIdOrderByPostJobConditionIdAsc(postId))
			.extracting(PostJobCondition::getJobCondition)
			.containsExactly(JobCondition.FULL_TIME, JobCondition.DORMITORY);
	}

	@Test
	void 일반회원도_구직을_쓸_수_있고_업체를_등록한_회원이_써도_업체가_붙지_않는다() throws Exception {
		Long byGeneral = createdId(create(general, body("SEEK", "구직", JOB_SUB)).andExpect(status().isCreated()));
		Long byOwner = createdId(create(owner, body("SEEK", "구직", JOB_SUB)).andExpect(status().isCreated()));

		assertThat(postRepository.findById(byGeneral).orElseThrow().getPostType()).isEqualTo(PostType.JOB_SEEK);
		assertThat(postRepository.findById(byGeneral).orElseThrow().getCompanyId()).isNull();
		assertThat(postRepository.findById(byOwner).orElseThrow().getCompanyId()).isNull();
	}

	@Test
	void 일반회원이나_업체_없는_기업회원은_구인을_쓸_수_없다() throws Exception {
		create(general, body("OFFER", "구인", JOB_SUB))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("COMPANY_MEMBER_REQUIRED"));
		create(companyMemberWithoutCompany, body("OFFER", "구인", JOB_SUB))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("COMPANY_REGISTRATION_REQUIRED"));
		assertThat(postRepository.count()).isZero();
	}

	@Test
	void 직무_분류가_아닌_분류를_고르면_400_INVALID_CATEGORY다() throws Exception {
		create(general, body("SEEK", "구직", TRADE_SUB))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_CATEGORY"));
		assertThat(postRepository.count()).isZero();
	}

	@Test
	void 기술_자격_첨부_필터_말고_빈_칸이_있으면_칸별_사유와_함께_400이다() throws Exception {
		String body = body("SEEK", "구직", JOB_SUB)
			.replace("\"jobType\": \"SEEK\",", "")
			.replace("\"careerText\": \"7년\"", "\"careerText\": \"\"");

		create(general, body)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[*].field").value(containsInAnyOrder("jobType", "careerText")));
	}

	@Test
	void 기술_자격을_보내지_않아도_등록된다() throws Exception {
		String body = body("SEEK", "구직", JOB_SUB)
			.replace("\"skills\": [\"인쇄기 운전 · 조색\", \"원단 교체 · 품질 확인\"],", "")
			.replace("\"certificates\": [\"지게차 운전 자격\"],", "");
		Long postId = createdId(create(general, body).andExpect(status().isCreated()));

		assertThat(postJobQualificationRepository.findByPostIdOrderByPostJobQualificationIdAsc(postId)).isEmpty();
	}

	@Test
	void 로그인하지_않으면_401이다() throws Exception {
		mockMvc.perform(post("/api/v1/jobs")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("SEEK", "구직", JOB_SUB)))
			.andExpect(status().isUnauthorized());
	}

	// ---------- 목록 ----------

	@Test
	void 목록은_종류별로_모집중인_글만_최신순으로_나오고_카드에_업체와_기술이_붙는다() throws Exception {
		Long older = createdId(create(owner, body("OFFER", "먼저 쓴 구인", JOB_SUB)));
		Long closed = createdId(create(owner, body("OFFER", "마감된 구인", JOB_SUB)));
		close(closed);
		Long newer = createdId(create(owner, body("OFFER", "나중 쓴 구인", JOB_SUB)));
		Long seeking = createdId(create(general, body("SEEK", "구직 글", JOB_SUB)));

		mockMvc.perform(get("/api/v1/jobs").param("jobType", "OFFER"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(newer.intValue(), older.intValue())))
			.andExpect(jsonPath("$.data.content[0].companyId").value(ownerCompanyId))
			.andExpect(jsonPath("$.data.content[0].companyName").value("팩허브 푸드"))
			.andExpect(jsonPath("$.data.content[0].jobRole").value("그라비아 인쇄"))
			.andExpect(jsonPath("$.data.content[0].careerText").value("7년"))
			.andExpect(jsonPath("$.data.content[0].skills").value(contains("인쇄기 운전 · 조색", "원단 교체 · 품질 확인")));
		mockMvc.perform(get("/api/v1/jobs").param("jobType", "SEEK"))
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(seeking.intValue())))
			.andExpect(jsonPath("$.data.content[0].companyId").doesNotExist());
	}

	@Test
	void 구인_목록_카드에는_업체_로고_주소가_붙고_로고가_없는_업체와_구직_글은_null이다() throws Exception {
		Long logoOwner = saveMember("job-logo@test.com", "010-9600-0004", MemberType.COMPANY);
		Long logoFileId = fileRepository.save(File.register(logoOwner, "로고.png",
			"company-logo/" + logoOwner + "/" + UUID.randomUUID() + ".png", "image/png", 1024)).getFileId();
		Long logoCompanyId = companyRepository.save(companyBuilder(logoOwner).logoFileId(logoFileId).build())
			.getCompanyId();
		Long withLogo = createdId(create(logoOwner, body("OFFER", "로고 있는 업체 구인", JOB_SUB)));
		Long withoutLogo = createdId(create(owner, body("OFFER", "로고 없는 업체 구인", JOB_SUB)));
		createdId(create(general, body("SEEK", "구직 글", JOB_SUB)));
		String logoKey = fileRepository.findById(logoFileId).orElseThrow().getStorageKey();

		mockMvc.perform(get("/api/v1/jobs").param("jobType", "OFFER"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(withoutLogo.intValue(), withLogo.intValue())))
			.andExpect(jsonPath("$.data.content[0].companyLogoUrl").value(nullValue()))
			.andExpect(jsonPath("$.data.content[1].companyId").value(logoCompanyId))
			.andExpect(jsonPath("$.data.content[1].companyLogoUrl").value(containsString(logoKey)));
		mockMvc.perform(get("/api/v1/jobs").param("jobType", "SEEK"))
			.andExpect(jsonPath("$.data.content[0].companyLogoUrl").value(nullValue()));
	}

	@Test
	void jobType이_없으면_400이다() throws Exception {
		mockMvc.perform(get("/api/v1/jobs"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void 대분류_추가조건_지역_검색어로_거른다() throws Exception {
		Long printing = createdId(create(general, body("SEEK", "인쇄 기장 구직", JOB_SUB)
			.replace("\"jobConditions\": []", "\"jobConditions\": [\"CHIEF_OPERATOR\"]")
			.replace("\"regions\": []", "\"regions\": [\"GYEONGGI_NORTH\"]")));
		Long plate = createdId(create(general, body("SEEK", "동판 조각 구직", OTHER_JOB_SUB)));

		mockMvc.perform(get("/api/v1/jobs").param("jobType", "SEEK").param("categoryIds", String.valueOf(JOB_PARENT)))
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(printing.intValue())));
		mockMvc.perform(get("/api/v1/jobs").param("jobType", "SEEK").param("jobConditions", "CHIEF_OPERATOR"))
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(printing.intValue())));
		mockMvc.perform(get("/api/v1/jobs").param("jobType", "SEEK").param("regions", "GYEONGGI_NORTH"))
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(printing.intValue())));
		mockMvc.perform(get("/api/v1/jobs").param("jobType", "SEEK").param("keyword", "동판"))
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(plate.intValue())));
	}

	@Test
	void 구인_글은_업체명으로도_찾는다() throws Exception {
		Long offer = createdId(create(owner, body("OFFER", "인쇄 경력자 구인", JOB_SUB)));

		mockMvc.perform(get("/api/v1/jobs").param("jobType", "OFFER").param("keyword", "팩허브"))
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(offer.intValue())));
	}

	// ---------- 상세 ----------

	@Test
	void 구인_상세에는_구인구직_칸과_업체와_기술_자격과_필터가_나온다() throws Exception {
		Long postId = createdId(create(owner, body("OFFER", "그라비아 인쇄 경력자 구인", JOB_SUB)
			.replace("\"jobConditions\": []", "\"jobConditions\": [\"TWO_SHIFT\"]")));

		mockMvc.perform(get("/api/v1/jobs/{postId}", postId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.jobType").value("OFFER"))
			.andExpect(jsonPath("$.data.salaryText").value("연봉 4,500만 원 이상"))
			.andExpect(jsonPath("$.data.shiftWork").value("협의 가능"))
			.andExpect(jsonPath("$.data.skills").value(contains("인쇄기 운전 · 조색", "원단 교체 · 품질 확인")))
			.andExpect(jsonPath("$.data.certificates").value(contains("지게차 운전 자격")))
			.andExpect(jsonPath("$.data.categories[0].categoryId").value(JOB_SUB))
			.andExpect(jsonPath("$.data.categories[0].parentName").value("인쇄"))
			.andExpect(jsonPath("$.data.jobConditions[0].label").value("2교대"))
			.andExpect(jsonPath("$.data.writer.companyId").value(ownerCompanyId))
			.andExpect(jsonPath("$.data.contact.phone").value("010-9600-0001"))
			// 연락시간은 업체 등록 때 넣은 영업시간이다
			.andExpect(jsonPath("$.data.contact.hours").value("09:00 - 18:00"));
	}

	@Test
	void 구직_상세의_작성자에는_업체가_없고_마감된_글도_볼_수_있다() throws Exception {
		Long postId = createdId(create(general, body("SEEK", "구직", JOB_SUB)));
		close(postId);

		mockMvc.perform(get("/api/v1/jobs/{postId}", postId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("CLOSED"))
			.andExpect(jsonPath("$.data.writer.memberId").value(general))
			.andExpect(jsonPath("$.data.writer.companyId").doesNotExist())
			// 업체가 없는 글은 연락시간도 없다
			.andExpect(jsonPath("$.data.contact.hours").value(nullValue()));
	}

	@Test
	void 의뢰_글_번호로_구인구직_상세를_찾으면_404다() throws Exception {
		Long requestPostId = postRepository.save(Post.builder()
			.memberId(owner).companyId(ownerCompanyId).postType(PostType.REQUEST)
			.title("의뢰 글").content("내용").isContactPublic(true).build()).getPostId();

		mockMvc.perform(get("/api/v1/jobs/{postId}", requestPostId))
			.andExpect(status().isNotFound());
	}

	// ---------- 수정 ----------

	@Test
	void 수정하면_보낸_값으로_바뀌고_기술_자격_조건도_바뀐다() throws Exception {
		Long postId = createdId(create(general, body("SEEK", "처음", JOB_SUB)
			.replace("\"jobConditions\": []", "\"jobConditions\": [\"URGENT\"]")));

		update(general, postId, body("SEEK", "바꾼 제목", OTHER_JOB_SUB)
			.replace("\"skills\": [\"인쇄기 운전 · 조색\", \"원단 교체 · 품질 확인\"]", "\"skills\": [\"동판 조각\"]")
			.replace("\"certificates\": [\"지게차 운전 자격\"]", "\"certificates\": []"))
			.andExpect(status().isOk());

		assertThat(postRepository.findById(postId).orElseThrow().getTitle()).isEqualTo("바꾼 제목");
		assertThat(postJobQualificationRepository.findByPostIdOrderByPostJobQualificationIdAsc(postId))
			.extracting(PostJobQualification::getContent)
			.containsExactly("동판 조각");
		assertThat(postJobConditionRepository.findByPostIdOrderByPostJobConditionIdAsc(postId)).isEmpty();
	}

	@Test
	void 구직을_구인으로_바꿔_수정하면_400이다() throws Exception {
		Long postId = createdId(create(owner, body("SEEK", "구직", JOB_SUB)));

		update(owner, postId, body("OFFER", "구직", JOB_SUB))
			.andExpect(status().isBadRequest());
	}

	@Test
	void 마감된_글은_수정할_수_없고_남의_글은_403이다() throws Exception {
		Long postId = createdId(create(general, body("SEEK", "구직", JOB_SUB)));

		update(owner, postId, body("SEEK", "남이 수정", JOB_SUB))
			.andExpect(status().isForbidden());
		close(postId);
		update(general, postId, body("SEEK", "바꾼 제목", JOB_SUB))
			.andExpect(status().isConflict());
	}

	// ---------- 도우미 ----------

	private ResultActions create(long memberId, String body) throws Exception {
		return mockMvc.perform(post("/api/v1/jobs")
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private ResultActions update(long memberId, long postId, String body) throws Exception {
		return mockMvc.perform(put("/api/v1/jobs/{postId}", postId)
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private Long createdId(ResultActions result) throws Exception {
		String json = result.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(json, "$.data.postId")).longValue();
	}

	/** 피그마 6-3 예시 값 */
	private String body(String jobType, String title, long categoryId) {
		return """
			{
			  "jobType": "%s",
			  "categoryIds": [%d],
			  "title": "%s",
			  "content": "상세정보",
			  "isContactPublic": true,
			  "jobRole": "그라비아 인쇄",
			  "employmentType": "정규직",
			  "salaryText": "연봉 4,500만 원 이상",
			  "workRegion": "파주 · 고양 · 김포",
			  "careerText": "7년",
			  "startDateText": "즉시 가능",
			  "shiftWork": "협의 가능",
			  "skills": ["인쇄기 운전 · 조색", "원단 교체 · 품질 확인"],
			  "certificates": ["지게차 운전 자격"],
			  "fileIds": [],
			  "regions": [],
			  "jobConditions": []
			}
			""".formatted(jobType, categoryId, title);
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

	private Long saveCompany(Long memberId) {
		return companyRepository.save(companyBuilder(memberId).build()).getCompanyId();
	}

	private Company.CompanyBuilder companyBuilder(Long memberId) {
		return Company.builder()
			.memberId(memberId)
			.name("팩허브 푸드")
			.industry("그라비아 인쇄")
			.products("파우치")
			.businessHours("09:00 - 18:00")
			.contactPhone("02-1234-5678")
			.address("경기 파주시 1")
			.representativeName("홍길동")
			.foundedDate(LocalDate.of(2015, 3, 2))
			.employeeCount(12)
			.description("설명");
	}
}
