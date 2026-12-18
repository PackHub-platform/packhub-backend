package com.example.packhub.domain.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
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
import com.example.packhub.domain.filter.entity.TradeCondition;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostStatus;
import com.example.packhub.domain.post.entity.PostTrade;
import com.example.packhub.domain.post.entity.PostTradeCondition;
import com.example.packhub.domain.post.entity.PostType;
import com.example.packhub.domain.post.repository.PostAttachmentRepository;
import com.example.packhub.domain.post.repository.PostCategoryRepository;
import com.example.packhub.domain.post.repository.PostCertificationRepository;
import com.example.packhub.domain.post.repository.PostProductionConditionRepository;
import com.example.packhub.domain.post.repository.PostRegionRepository;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.domain.post.repository.PostTradeConditionRepository;
import com.example.packhub.domain.post.repository.PostTradeRepository;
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
 * 중고장터 API (7-1 목록, 7-2 상세, 7-3·7-4 등록, 수정).
 * 카테고리·필터·첨부 저장 규칙은 의뢰 테스트에서 자세히 보고, 여기서는 중고장터만의 규칙
 * (일반회원도 등록, 중고거래 분류, 팔기·사기 탭, 판매완료 노출, 가격순, 대표 사진)을 본다.
 * 요청이 실제로 커밋되므로 테스트마다 데이터를 직접 지운다. 분류(Category)는 기초 데이터라 지우지 않는다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, RequestQueryApiTest.FakeS3Config.class})
class TradeApiTest {

	/** 중고거래 기초 데이터: 10300 = 대분류 "원단·가공·성형설비", 10311 = 그 아래 "합지기", 10200 = "인쇄설비"의 10201 "그라비아 인쇄기" */
	private static final long TRADE_PARENT = 10300L;
	private static final long TRADE_SUB = 10311L;
	private static final long OTHER_TRADE_SUB = 10201L;
	/** 업체·의뢰·외주 분류(COMMON). 중고장터에서는 고를 수 없다 */
	private static final long COMMON_SUB = 105L;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private PostRepository postRepository;

	@Autowired
	private PostTradeRepository postTradeRepository;

	@Autowired
	private PostTradeConditionRepository postTradeConditionRepository;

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
	private Long general;

	@BeforeEach
	void setUp() {
		owner = saveMember("tr-owner@test.com", "010-9500-0001", MemberType.COMPANY);
		general = saveMember("tr-general@test.com", "010-9500-0002", MemberType.GENERAL);
		ownerCompanyId = saveCompany(owner);
	}

	@AfterEach
	void cleanUp() {
		postAttachmentRepository.deleteAllInBatch();
		postCategoryRepository.deleteAllInBatch();
		postRegionRepository.deleteAllInBatch();
		postProductionConditionRepository.deleteAllInBatch();
		postCertificationRepository.deleteAllInBatch();
		postTradeConditionRepository.deleteAllInBatch();
		postTradeRepository.deleteAllInBatch();
		postRepository.deleteAllInBatch();
		companyRepository.deleteAllInBatch();
		fileRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	// ---------- 선택지 ----------

	@Test
	void 상품상태_거래조건_목록은_로그인_없이_문서_순서대로_나온다() throws Exception {
		mockMvc.perform(get("/api/v1/trade-conditions"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(TradeCondition.values().length))
			.andExpect(jsonPath("$.data[0].code").value("NEW_UNUSED"))
			.andExpect(jsonPath("$.data[0].label").value("신품·미사용품"));
	}

	@Test
	void 중고거래_분류는_domain_TRADE로_조회된다() throws Exception {
		mockMvc.perform(get("/api/v1/categories").param("domain", "TRADE"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].categoryId").value(10100));
	}

	// ---------- 등록 ----------

	@Test
	void 일반회원도_팔기를_등록할_수_있고_업체_없이_저장된다() throws Exception {
		String body = body("SELL", "그라비아 인쇄기 판매", TRADE_SUB, 85_000_000, "[]")
			.replace("\"tradeConditions\": []", "\"tradeConditions\": [\"WORKING\", \"PRICE_NEGOTIABLE\", \"WORKING\"]");
		Long postId = createdId(create(general, body)
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.status").value("OPEN")));

		Post post = postRepository.findById(postId).orElseThrow();
		assertThat(post.getPostType()).isEqualTo(PostType.TRADE_SELL);
		assertThat(post.getCompanyId()).isNull();
		PostTrade detail = postTradeRepository.findById(postId).orElseThrow();
		assertThat(detail.getPrice()).isEqualTo(85_000_000L);
		assertThat(detail.getQuantity()).isEqualTo("1대");
		assertThat(detail.getItemCondition()).isEqualTo("정상 작동 · 사용감 있음");
		// 같은 값은 한 번만, 보낸 순서대로
		assertThat(postTradeConditionRepository.findByPostIdOrderByPostTradeConditionIdAsc(postId))
			.extracting(PostTradeCondition::getTradeCondition)
			.containsExactly(TradeCondition.WORKING, TradeCondition.PRICE_NEGOTIABLE);
	}

	@Test
	void 업체를_등록한_회원이_쓰면_글에_업체가_붙고_사기도_등록된다() throws Exception {
		Long postId = createdId(create(owner, body("BUY", "합지기 구매", TRADE_SUB, 30_000_000, "[]"))
			.andExpect(status().isCreated()));

		Post post = postRepository.findById(postId).orElseThrow();
		assertThat(post.getPostType()).isEqualTo(PostType.TRADE_BUY);
		assertThat(post.getCompanyId()).isEqualTo(ownerCompanyId);
	}

	@Test
	void 업체_의뢰_외주_분류를_고르면_400_INVALID_CATEGORY다() throws Exception {
		create(general, body("SELL", "판매", COMMON_SUB, 1000, "[]"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_CATEGORY"));
		assertThat(postRepository.count()).isZero();
	}

	@Test
	void 첨부와_필터_말고_빈_칸이_있으면_칸별_사유와_함께_400이다() throws Exception {
		String body = body("SELL", "판매", TRADE_SUB, 1000, "[]")
			.replace("\"tradeType\": \"SELL\",", "")
			.replace("\"inspection\": \"현장 방문 및 시운전 가능\"", "\"inspection\": \"\"");

		create(general, body)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[*].field").value(containsInAnyOrder("tradeType", "inspection")));
	}

	@Test
	void 로그인하지_않으면_401이다() throws Exception {
		mockMvc.perform(post("/api/v1/trades")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("SELL", "판매", TRADE_SUB, 1000, "[]")))
			.andExpect(status().isUnauthorized());
	}

	// ---------- 목록 ----------

	@Test
	void 목록은_탭별로_나오고_판매완료도_함께_나온다() throws Exception {
		Long selling = createdId(create(general, body("SELL", "거래중 판매", TRADE_SUB, 1000, "[]")));
		Long sold = createdId(create(general, body("SELL", "판매완료", TRADE_SUB, 1000, "[]")));
		close(sold);
		Long buying = createdId(create(general, body("BUY", "구매 글", TRADE_SUB, 1000, "[]")));

		mockMvc.perform(get("/api/v1/trades").param("tradeType", "SELL"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(sold.intValue(), selling.intValue())))
			.andExpect(jsonPath("$.data.content[*].status").value(contains("CLOSED", "OPEN")))
			.andExpect(jsonPath("$.data.content[0].itemCondition").value("정상 작동 · 사용감 있음"))
			.andExpect(jsonPath("$.data.content[0].tradeRegion").value("경기 파주시"))
			.andExpect(jsonPath("$.data.content[0].thumbnailUrl").doesNotExist());
		mockMvc.perform(get("/api/v1/trades").param("tradeType", "BUY"))
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(buying.intValue())));
	}

	@Test
	void tradeType이_없으면_400이다() throws Exception {
		mockMvc.perform(get("/api/v1/trades"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void 가격순으로_정렬된다() throws Exception {
		Long cheap = createdId(create(general, body("SELL", "싼 것", TRADE_SUB, 1000, "[]")));
		Long expensive = createdId(create(general, body("SELL", "비싼 것", TRADE_SUB, 9000, "[]")));
		Long middle = createdId(create(general, body("SELL", "중간", TRADE_SUB, 5000, "[]")));

		mockMvc.perform(get("/api/v1/trades").param("tradeType", "SELL").param("sort", "PRICE_ASC"))
			.andExpect(jsonPath("$.data.content[*].postId")
				.value(contains(cheap.intValue(), middle.intValue(), expensive.intValue())));
		mockMvc.perform(get("/api/v1/trades").param("tradeType", "SELL").param("sort", "PRICE_DESC"))
			.andExpect(jsonPath("$.data.content[*].postId")
				.value(contains(expensive.intValue(), middle.intValue(), cheap.intValue())));
	}

	@Test
	void 대분류_상품상태_검색어로_거른다() throws Exception {
		Long laminator = createdId(create(general, body("SELL", "합지기 판매", TRADE_SUB, 1000, "[]")
			.replace("\"tradeConditions\": []", "\"tradeConditions\": [\"URGENT_SALE\"]")));
		Long printer = createdId(create(general, body("SELL", "인쇄기 판매", OTHER_TRADE_SUB, 1000, "[]")));

		mockMvc.perform(get("/api/v1/trades").param("tradeType", "SELL").param("categoryIds", String.valueOf(TRADE_PARENT)))
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(laminator.intValue())));
		mockMvc.perform(get("/api/v1/trades").param("tradeType", "SELL").param("tradeConditions", "URGENT_SALE"))
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(laminator.intValue())));
		mockMvc.perform(get("/api/v1/trades").param("tradeType", "SELL").param("keyword", "인쇄기"))
			.andExpect(jsonPath("$.data.content[*].postId").value(contains(printer.intValue())));
	}

	@Test
	void 카드에는_첫_번째_상품_사진_주소가_붙는다() throws Exception {
		Long document = saveFile(general, FilePurpose.POST_DOCUMENT, "application/pdf");
		Long firstImage = saveFile(general, FilePurpose.POST_IMAGE, "image/png");
		Long secondImage = saveFile(general, FilePurpose.POST_IMAGE, "image/png");
		createdId(create(general, body("SELL", "사진 있는 글", TRADE_SUB, 1000,
			"[" + document + ", " + firstImage + ", " + secondImage + "]")));
		String firstImageKey = fileRepository.findById(firstImage).orElseThrow().getStorageKey();

		mockMvc.perform(get("/api/v1/trades").param("tradeType", "SELL"))
			.andExpect(jsonPath("$.data.content[0].thumbnailUrl").value(containsString(firstImageKey)));
	}

	// ---------- 상세 ----------

	@Test
	void 상세에는_중고장터_칸과_작성자와_필터가_나온다() throws Exception {
		Long postId = createdId(create(general, body("SELL", "그라비아 인쇄기", TRADE_SUB, 85_000_000, "[]")
			.replace("\"tradeConditions\": []", "\"tradeConditions\": [\"USED\"]")));

		mockMvc.perform(get("/api/v1/trades/{postId}", postId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.tradeType").value("SELL"))
			.andExpect(jsonPath("$.data.price").value(85_000_000))
			.andExpect(jsonPath("$.data.quantity").value("1대"))
			.andExpect(jsonPath("$.data.tradeMethod").value("직거래 · 화물운송"))
			.andExpect(jsonPath("$.data.categories[0].categoryId").value(TRADE_SUB))
			.andExpect(jsonPath("$.data.categories[0].parentName").value("원단·가공·성형설비"))
			.andExpect(jsonPath("$.data.tradeConditions[0].label").value("중고·사용품"))
			.andExpect(jsonPath("$.data.writer.memberId").value(general))
			.andExpect(jsonPath("$.data.writer.companyId").doesNotExist())
			.andExpect(jsonPath("$.data.contact.phone").value("010-9500-0002"));
	}

	@Test
	void 의뢰_글_번호로_중고장터_상세를_찾으면_404다() throws Exception {
		Long requestPostId = postRepository.save(Post.builder()
			.memberId(owner).companyId(ownerCompanyId).postType(PostType.REQUEST)
			.title("의뢰 글").content("내용").isContactPublic(true).build()).getPostId();

		mockMvc.perform(get("/api/v1/trades/{postId}", requestPostId))
			.andExpect(status().isNotFound());
	}

	// ---------- 수정 ----------

	@Test
	void 수정하면_보낸_값으로_바뀌고_상품상태도_바뀐다() throws Exception {
		Long postId = createdId(create(general, body("SELL", "처음", TRADE_SUB, 1000, "[]")
			.replace("\"tradeConditions\": []", "\"tradeConditions\": [\"USED\"]")));

		update(general, postId, body("SELL", "바꾼 제목", OTHER_TRADE_SUB, 2000, "[]"))
			.andExpect(status().isOk());

		assertThat(postRepository.findById(postId).orElseThrow().getTitle()).isEqualTo("바꾼 제목");
		assertThat(postTradeRepository.findById(postId).orElseThrow().getPrice()).isEqualTo(2000L);
		assertThat(postTradeConditionRepository.findByPostIdOrderByPostTradeConditionIdAsc(postId)).isEmpty();
	}

	@Test
	void 팔기를_사기로_바꿔_수정하면_400이다() throws Exception {
		Long postId = createdId(create(general, body("SELL", "판매", TRADE_SUB, 1000, "[]")));

		update(general, postId, body("BUY", "판매", TRADE_SUB, 1000, "[]"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void 판매완료된_글은_수정할_수_없고_남의_글은_403이다() throws Exception {
		Long postId = createdId(create(general, body("SELL", "판매", TRADE_SUB, 1000, "[]")));

		update(owner, postId, body("SELL", "남이 수정", TRADE_SUB, 1000, "[]"))
			.andExpect(status().isForbidden());
		close(postId);
		update(general, postId, body("SELL", "바꾼 제목", TRADE_SUB, 1000, "[]"))
			.andExpect(status().isConflict());
	}

	// ---------- 도우미 ----------

	private ResultActions create(long memberId, String body) throws Exception {
		return mockMvc.perform(post("/api/v1/trades")
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private ResultActions update(long memberId, long postId, String body) throws Exception {
		return mockMvc.perform(put("/api/v1/trades/{postId}", postId)
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private Long createdId(ResultActions result) throws Exception {
		String json = result.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(json, "$.data.postId")).longValue();
	}

	/** 피그마 7-2-a 예시 값 */
	private String body(String tradeType, String title, long categoryId, long price, String fileIds) {
		return """
			{
			  "tradeType": "%s",
			  "categoryIds": [%d],
			  "title": "%s",
			  "content": "상세정보",
			  "isContactPublic": true,
			  "price": %d,
			  "quantity": "1대",
			  "itemCondition": "정상 작동 · 사용감 있음",
			  "tradeRegion": "경기 파주시",
			  "tradeTerms": "부가세 별도 · 합의 가능",
			  "inspection": "현장 방문 및 시운전 가능",
			  "shippingTerms": "구매자 부담",
			  "tradeMethod": "직거래 · 화물운송",
			  "fileIds": %s,
			  "regions": [],
			  "tradeConditions": []
			}
			""".formatted(tradeType, categoryId, title, price, fileIds);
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
		return companyRepository.save(Company.builder()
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
