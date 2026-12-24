package com.example.packhub.domain.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.inquiry.entity.Inquiry;
import com.example.packhub.domain.inquiry.entity.InquiryType;
import com.example.packhub.domain.inquiry.repository.InquiryRepository;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.notice.entity.Notice;
import com.example.packhub.domain.notice.entity.NoticeStatus;
import com.example.packhub.domain.notice.repository.NoticeRepository;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostType;
import com.example.packhub.domain.post.entity.PostVisibility;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.domain.report.entity.Report;
import com.example.packhub.domain.report.entity.ReportReason;
import com.example.packhub.domain.report.entity.ReportTargetType;
import com.example.packhub.domain.report.repository.ReportRepository;
import com.example.packhub.global.security.jwt.JwtProvider;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** 관리자 운영 관리 목록 (15-4), 게시글 관리 (15-7) */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AdminOperationApiTest {

	private static final LocalDateTime BASE = LocalDateTime.of(2026, 12, 1, 9, 0);

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private ReportRepository reportRepository;

	@Autowired
	private InquiryRepository inquiryRepository;

	@Autowired
	private NoticeRepository noticeRepository;

	@Autowired
	private PostRepository postRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private JwtProvider jwtProvider;

	private Long admin;
	private Long writer;

	@BeforeEach
	void setUp() {
		admin = memberRepository.save(Member.signUp("op-admin@test.com", "encoded", "관리자", "01096200000",
			MemberType.GENERAL)).getMemberId();
		writer = memberRepository.save(Member.signUp("op-writer@test.com", "encoded", "김작성", "01096200001",
			MemberType.GENERAL)).getMemberId();
	}

	@AfterEach
	void cleanUp() {
		reportRepository.deleteAllInBatch();
		inquiryRepository.deleteAllInBatch();
		noticeRepository.deleteAllInBatch();
		postRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	@Test
	void 네_유형을_최신_순으로_섞어서_보여주고_삭제된_것은_빼고_숨긴_것은_넣는다() throws Exception {
		Long report = saveReport("중고거래 / 그라비아 인쇄기", ReportReason.FALSE_INFO, 1);
		Long inquiry = saveInquiry("회원정보 수정 방법", 2);
		Long hiddenPost = savePost("지퍼파우치 제작 의뢰", PostType.REQUEST, 3);
		jdbcTemplate.update("UPDATE Post SET visibility = 'HIDDEN' WHERE postId = ?", hiddenPost);
		Long hiddenNotice = saveNotice("팩허브 서비스 이용 안내", NoticeStatus.HIDDEN, 4);
		Long deletedInquiry = saveInquiry("삭제된 문의", 5);
		markDeleted("Inquiry", "inquiryId", deletedInquiry);
		Long deletedNotice = saveNotice("삭제된 공지", NoticeStatus.PUBLISHED, 6);
		markDeleted("Notice", "noticeId", deletedNotice);
		Long deletedPost = savePost("삭제된 글", PostType.TRADE_SELL, 7);
		markDeleted("Post", "postId", deletedPost);

		operations("")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(4))
			.andExpect(jsonPath("$.data.content[0].type").value("NOTICE"))
			.andExpect(jsonPath("$.data.content[0].id").value(hiddenNotice))
			.andExpect(jsonPath("$.data.content[0].status").value("HIDDEN"))
			.andExpect(jsonPath("$.data.content[0].postType").value(nullValue()))
			.andExpect(jsonPath("$.data.content[1].type").value("POST"))
			.andExpect(jsonPath("$.data.content[1].id").value(hiddenPost))
			.andExpect(jsonPath("$.data.content[1].title").value("지퍼파우치 제작 의뢰"))
			.andExpect(jsonPath("$.data.content[1].status").value("HIDDEN"))
			.andExpect(jsonPath("$.data.content[1].postType").value("REQUEST"))
			.andExpect(jsonPath("$.data.content[2].type").value("INQUIRY"))
			.andExpect(jsonPath("$.data.content[2].id").value(inquiry))
			.andExpect(jsonPath("$.data.content[2].status").value("WAITING"))
			.andExpect(jsonPath("$.data.content[3].type").value("REPORT"))
			.andExpect(jsonPath("$.data.content[3].id").value(report))
			.andExpect(jsonPath("$.data.content[3].title").value("허위 정보 신고"))
			.andExpect(jsonPath("$.data.content[3].status").value("PENDING"))
			.andExpect(jsonPath("$.data.content[3].createdAt").value("2026-12-01T10:00:00"));
	}

	@Test
	void 유형으로_거른다() throws Exception {
		Long report = saveReport("업체 / 예시포장", ReportReason.SPAM_AD, 1);
		Long inquiry = saveInquiry("문의", 2);
		Long notice = saveNotice("공지", NoticeStatus.PUBLISHED, 3);
		Long post = savePost("글", PostType.OUTSOURCING, 4);

		assertThat(ids("type=REPORT")).containsExactly(report);
		assertThat(ids("type=INQUIRY")).containsExactly(inquiry);
		assertThat(ids("type=NOTICE")).containsExactly(notice);
		assertThat(ids("type=POST")).containsExactly(post);
		operations("type=MEMBER").andExpect(status().isBadRequest());
	}

	@Test
	void 검색어는_제목에서_찾고_신고는_대상_스냅샷에서_찾는다() throws Exception {
		Long report = saveReport("중고거래 / 파우치 판매", ReportReason.FRAUD, 1);
		saveReport("업체 / 예시포장", ReportReason.FRAUD, 2);
		Long inquiry = saveInquiry("파우치 결제 문의", 3);
		Long notice = saveNotice("파우치 기능 안내", NoticeStatus.PUBLISHED, 4);
		Long post = savePost("지퍼파우치 제작", PostType.REQUEST, 5);
		saveInquiry("100% 환불", 6);
		savePost("무관한 글", PostType.REQUEST, 7);

		assertThat(ids("keyword=파우치")).containsExactly(post, notice, inquiry, report);
		assertThat(ids("keyword=%")).hasSize(1);
		assertThat(ids("keyword=사기")).isEmpty();
	}

	@Test
	void 페이지를_나눠서_준다() throws Exception {
		Long first = saveInquiry("첫째", 1);
		saveInquiry("둘째", 2);
		saveInquiry("셋째", 3);

		operations("page=2&size=2")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.page").value(2))
			.andExpect(jsonPath("$.data.size").value(2))
			.andExpect(jsonPath("$.data.totalElements").value(3))
			.andExpect(jsonPath("$.data.totalPages").value(2))
			.andExpect(jsonPath("$.data.content.length()").value(1))
			.andExpect(jsonPath("$.data.content[0].id").value(first));
		operations("page=3&size=2")
			.andExpect(jsonPath("$.data.totalElements").value(3))
			.andExpect(jsonPath("$.data.content.length()").value(0));
		operations("size=51").andExpect(status().isBadRequest());
	}

	@Test
	void 게시글을_숨기고_다시_보이게_하며_같은_요청을_여러_번_보내도_200() throws Exception {
		Long post = savePost("지퍼파우치 제작 의뢰", PostType.REQUEST, 1);

		for (int i = 0; i < 2; i++) {
			changeVisibility(post, "HIDDEN")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.postId").value(post))
				.andExpect(jsonPath("$.data.postType").value("REQUEST"))
				.andExpect(jsonPath("$.data.visibility").value("HIDDEN"));
		}
		assertThat(postRepository.findById(post).orElseThrow().getVisibility()).isEqualTo(PostVisibility.HIDDEN);

		for (int i = 0; i < 2; i++) {
			changeVisibility(post, "VISIBLE")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.visibility").value("VISIBLE"));
		}
		assertThat(postRepository.findById(post).orElseThrow().getVisibility()).isEqualTo(PostVisibility.VISIBLE);
	}

	@Test
	void 게시글을_삭제하면_목록에서_빠지고_다시_삭제하거나_숨기면_404() throws Exception {
		Long post = savePost("지퍼파우치 제작 의뢰", PostType.REQUEST, 1);

		mockMvc.perform(delete("/api/v1/admin/posts/" + post).header(HttpHeaders.AUTHORIZATION, adminBearer()))
			.andExpect(status().isOk());
		assertThat(postRepository.findById(post).orElseThrow().getDeletedAt()).isNotNull();
		assertThat(ids("type=POST")).isEmpty();

		mockMvc.perform(delete("/api/v1/admin/posts/" + post).header(HttpHeaders.AUTHORIZATION, adminBearer()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("POST_NOT_FOUND"));
		changeVisibility(post, "HIDDEN").andExpect(status().isNotFound());
		changeVisibility(999_999L, "VISIBLE").andExpect(status().isNotFound());
	}

	@Test
	void 관리자가_아니면_403_노출값이_없으면_400() throws Exception {
		Long post = savePost("글", PostType.REQUEST, 1);
		String user = "Bearer " + jwtProvider.createAccessToken(writer, "USER");

		mockMvc.perform(get("/api/v1/admin/operations").header(HttpHeaders.AUTHORIZATION, user))
			.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/v1/admin/posts/" + post + "/visibility").header(HttpHeaders.AUTHORIZATION, user)
				.contentType(MediaType.APPLICATION_JSON).content("{\"visibility\": \"HIDDEN\"}"))
			.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/v1/admin/posts/" + post).header(HttpHeaders.AUTHORIZATION, user))
			.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/v1/admin/posts/" + post + "/visibility").header(HttpHeaders.AUTHORIZATION, adminBearer())
				.contentType(MediaType.APPLICATION_JSON).content("{}"))
			.andExpect(status().isBadRequest());
	}

	private ResultActions operations(String query) throws Exception {
		return mockMvc.perform(get("/api/v1/admin/operations?" + query)
			.header(HttpHeaders.AUTHORIZATION, adminBearer()));
	}

	private List<Long> ids(String query) throws Exception {
		String body = operations(query).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		List<Number> ids = JsonPath.read(body, "$.data.content[*].id");
		return ids.stream().map(Number::longValue).toList();
	}

	private ResultActions changeVisibility(Long postId, String visibility) throws Exception {
		return mockMvc.perform(put("/api/v1/admin/posts/" + postId + "/visibility")
			.header(HttpHeaders.AUTHORIZATION, adminBearer())
			.contentType(MediaType.APPLICATION_JSON).content("{\"visibility\": \"%s\"}".formatted(visibility)));
	}

	private String adminBearer() {
		return "Bearer " + jwtProvider.createAccessToken(admin, "ADMIN");
	}

	/** 등록 순서를 정하려고 createdAt을 BASE + hours로 옮긴다 */
	private void setCreatedAt(String table, String idColumn, Long id, int hours) {
		jdbcTemplate.update("UPDATE " + table + " SET createdAt = ? WHERE " + idColumn + " = ?",
			BASE.plusHours(hours), id);
	}

	private void markDeleted(String table, String idColumn, Long id) {
		jdbcTemplate.update("UPDATE " + table + " SET deletedAt = NOW() WHERE " + idColumn + " = ?", id);
	}

	private Long saveReport(String snapshot, ReportReason reason, int hours) {
		Long id = reportRepository.save(Report.submit(writer, ReportTargetType.POST, 1L, snapshot, reason, "내용",
			null)).getReportId();
		setCreatedAt("Report", "reportId", id, hours);
		return id;
	}

	private Long saveInquiry(String title, int hours) {
		Long id = inquiryRepository.save(Inquiry.write(writer, InquiryType.ACCOUNT, "contact@example.com", title,
			"문의 내용", null, LocalDateTime.now())).getInquiryId();
		setCreatedAt("Inquiry", "inquiryId", id, hours);
		return id;
	}

	private Long saveNotice(String title, NoticeStatus noticeStatus, int hours) {
		Long id = noticeRepository.save(Notice.write(admin, title, "공지 내용", noticeStatus, false, null))
			.getNoticeId();
		setCreatedAt("Notice", "noticeId", id, hours);
		return id;
	}

	private Long savePost(String title, PostType postType, int hours) {
		Long id = postRepository.save(Post.builder().memberId(writer).postType(postType).title(title).content("내용")
			.isContactPublic(true).build()).getPostId();
		setCreatedAt("Post", "postId", id, hours);
		return id;
	}
}
