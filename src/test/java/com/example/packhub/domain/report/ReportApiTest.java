package com.example.packhub.domain.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.chat.entity.ChatParticipant;
import com.example.packhub.domain.chat.entity.ChatRoom;
import com.example.packhub.domain.chat.repository.ChatParticipantRepository;
import com.example.packhub.domain.chat.repository.ChatRoomRepository;
import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.company.entity.CompanyVisibility;
import com.example.packhub.domain.company.repository.CompanyRepository;
import com.example.packhub.domain.file.entity.File;
import com.example.packhub.domain.file.entity.FilePurpose;
import com.example.packhub.domain.file.repository.FileRepository;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostType;
import com.example.packhub.domain.post.entity.PostVisibility;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.domain.report.entity.Report;
import com.example.packhub.domain.report.entity.ReportAction;
import com.example.packhub.domain.report.entity.ReportReason;
import com.example.packhub.domain.report.entity.ReportStatus;
import com.example.packhub.domain.report.entity.ReportTargetType;
import com.example.packhub.domain.report.repository.ReportRepository;
import com.example.packhub.global.security.jwt.JwtProvider;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** 신고 접수 (14-1)와 관리자 신고 처리 (15-5). 대상은 업체·게시글·채팅방 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ReportApiTest.FakeS3Config.class})
class ReportApiTest {

	/** 증빙자료 조회 URL은 서명만 계산하므로 AWS 키 없이도 돌도록 가짜 키를 쓴다 */
	@TestConfiguration(proxyBeanMethods = false)
	static class FakeS3Config {

		@Bean
		@Primary
		S3Presigner fakeS3Presigner() {
			return S3Presigner.builder()
				.region(Region.AP_NORTHEAST_2)
				.credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
				.build();
		}
	}

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ReportRepository reportRepository;

	@Autowired
	private PostRepository postRepository;

	@Autowired
	private CompanyRepository companyRepository;

	@Autowired
	private FileRepository fileRepository;

	@Autowired
	private ChatRoomRepository chatRoomRepository;

	@Autowired
	private ChatParticipantRepository chatParticipantRepository;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private JwtProvider jwtProvider;

	private Long reporter;
	private Long writer;
	private Long owner;
	private Long admin;
	private Long postId;
	private Long companyId;

	@BeforeEach
	void setUp() {
		reporter = saveMember("report-reporter@test.com", "01095400001", "김신고", MemberType.GENERAL);
		writer = saveMember("report-writer@test.com", "01095400002", "박작성", MemberType.GENERAL);
		owner = saveMember("report-owner@test.com", "01095400003", "최업체", MemberType.COMPANY);
		admin = saveMember("report-admin@test.com", "01095400004", "관리자", MemberType.GENERAL);
		postId = postRepository.save(Post.builder().memberId(writer).postType(PostType.TRADE_SELL)
			.title("중고 그라비아 인쇄기 판매").content("내용").isContactPublic(true).build()).getPostId();
		companyId = companyRepository.save(Company.builder()
			.memberId(owner).name("예시포장").industry("연포장").products("파우치").businessHours("09:00 - 18:00")
			.contactPhone("02-1234-5678").address("경기 안산시 단원구 1").representativeName("최업체")
			.foundedDate(LocalDate.of(2015, 3, 2)).employeeCount(12).description("소개").build()).getCompanyId();
	}

	@AfterEach
	void cleanUp() {
		reportRepository.deleteAllInBatch();
		chatParticipantRepository.deleteAllInBatch();
		chatRoomRepository.deleteAllInBatch();
		postRepository.deleteAllInBatch();
		companyRepository.deleteAllInBatch();
		fileRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	@Test
	void 게시글을_신고하면_처리_대기로_저장되고_신고_당시_정보가_남는다() throws Exception {
		Long fileId = saveFile(reporter, FilePurpose.REPORT_EVIDENCE, "증빙_01.jpg");

		long reportId = submitAndGetId(body("POST", postId, "FALSE_INFO", fileId));

		Report saved = reportRepository.findById(reportId).orElseThrow();
		assertThat(saved.getReporterId()).isEqualTo(reporter);
		assertThat(saved.getStatus()).isEqualTo(ReportStatus.PENDING);
		assertThat(saved.getTargetSnapshot()).isEqualTo("중고거래 / 중고 그라비아 인쇄기 판매");
		assertThat(saved.getEvidenceFileId()).isEqualTo(fileId);
	}

	@Test
	void 업체를_신고하면_업체명이_신고_당시_정보로_남는다() throws Exception {
		long reportId = submitAndGetId(body("COMPANY", companyId, "SPAM_AD", null));

		assertThat(reportRepository.findById(reportId).orElseThrow().getTargetSnapshot()).isEqualTo("업체 / 예시포장");
	}

	@Test
	void 없거나_숨긴_대상은_404다() throws Exception {
		hidePost(postId);
		Company company = companyRepository.findById(companyId).orElseThrow();
		company.hide();
		companyRepository.save(company);

		submit(reporter, body("POST", postId, "FALSE_INFO", null))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("POST_NOT_FOUND"));
		submit(reporter, body("COMPANY", companyId, "FALSE_INFO", null))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("COMPANY_NOT_FOUND"));
		submit(reporter, body("POST", 999_999L, "FALSE_INFO", null))
			.andExpect(status().isNotFound());
		assertThat(reportRepository.count()).isZero();
	}

	@Test
	void 본인_글이나_본인_업체는_신고할_수_없다() throws Exception {
		submit(writer, body("POST", postId, "FALSE_INFO", null))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("CANNOT_REPORT_OWN"));
		submit(owner, body("COMPANY", companyId, "FALSE_INFO", null))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("CANNOT_REPORT_OWN"));
		assertThat(reportRepository.count()).isZero();
	}

	@Test
	void 처리_대기_중인_같은_대상은_다시_신고할_수_없고_처리된_뒤에는_다시_신고할_수_있다() throws Exception {
		long reportId = submitAndGetId(body("POST", postId, "FALSE_INFO", null));

		submit(reporter, body("POST", postId, "ABUSE", null))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REPORT_ALREADY_SUBMITTED"));
		submit(writer, body("COMPANY", companyId, "ABUSE", null)).andExpect(status().isCreated());

		handle(reportId, "NONE", null).andExpect(status().isOk());
		submit(reporter, body("POST", postId, "ABUSE", null)).andExpect(status().isCreated());
	}

	@Test
	void 입력값이_틀리거나_증빙자료가_남의_파일이면_막는다() throws Exception {
		Long othersFile = saveFile(writer, FilePurpose.REPORT_EVIDENCE, "남의파일.jpg");
		Long postImage = saveFile(reporter, FilePurpose.POST_IMAGE, "게시글사진.jpg");

		submit(reporter, "{\"targetType\":\"POST\",\"targetId\":%d,\"reason\":\"FALSE_INFO\",\"content\":\" \"}"
			.formatted(postId))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
		submit(reporter, "{\"targetType\":\"MEMBER\",\"targetId\":1,\"reason\":\"FALSE_INFO\",\"content\":\"내용\"}")
			.andExpect(status().isBadRequest());
		submit(reporter, body("POST", postId, null, null))
			.andExpect(status().isBadRequest());
		submit(reporter, body("POST", postId, "FALSE_INFO", othersFile))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("FILE_ACCESS_DENIED"));
		submit(reporter, body("POST", postId, "FALSE_INFO", postImage))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("FILE_PURPOSE_MISMATCH"));
		assertThat(reportRepository.count()).isZero();
	}

	@Test
	void 관리자_목록은_최신_순이고_상태와_대상_종류로_거른다() throws Exception {
		long postReport = submitAndGetId(body("POST", postId, "FALSE_INFO", null));
		long companyReport = submitAndGetId(body("COMPANY", companyId, "SPAM_AD", null));
		handle(postReport, "NONE", null);

		mockMvc.perform(get("/api/v1/admin/reports").header(HttpHeaders.AUTHORIZATION, adminBearer()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(2))
			.andExpect(jsonPath("$.data.content[0].reportId").value(companyReport))
			.andExpect(jsonPath("$.data.content[0].targetSnapshot").value("업체 / 예시포장"))
			.andExpect(jsonPath("$.data.content[0].reason").value("SPAM_AD"))
			.andExpect(jsonPath("$.data.content[1].reportId").value(postReport))
			.andExpect(jsonPath("$.data.content[1].status").value("REJECTED"));
		mockMvc.perform(get("/api/v1/admin/reports").param("status", "PENDING")
				.header(HttpHeaders.AUTHORIZATION, adminBearer()))
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].reportId").value(companyReport));
		mockMvc.perform(get("/api/v1/admin/reports").param("targetType", "POST")
				.header(HttpHeaders.AUTHORIZATION, adminBearer()))
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].reportId").value(postReport));
	}

	@Test
	void 관리자_상세에_신고자와_대상의_지금_상태와_증빙자료가_나온다() throws Exception {
		Long fileId = saveFile(reporter, FilePurpose.REPORT_EVIDENCE, "증빙_01.jpg");
		long reportId = submitAndGetId(body("POST", postId, "FALSE_INFO", fileId));

		mockMvc.perform(get("/api/v1/admin/reports/{id}", reportId).header(HttpHeaders.AUTHORIZATION, adminBearer()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.reporterName").value("김신고"))
			.andExpect(jsonPath("$.data.content").value("등록된 정보가 실제와 다릅니다."))
			.andExpect(jsonPath("$.data.target.ownerMemberId").value(writer))
			.andExpect(jsonPath("$.data.target.ownerName").value("박작성"))
			.andExpect(jsonPath("$.data.target.title").value("중고 그라비아 인쇄기 판매"))
			.andExpect(jsonPath("$.data.target.postType").value("TRADE_SELL"))
			.andExpect(jsonPath("$.data.target.visibility").value("VISIBLE"))
			.andExpect(jsonPath("$.data.target.deleted").value(false))
			.andExpect(jsonPath("$.data.evidence.originalName").value("증빙_01.jpg"))
			.andExpect(jsonPath("$.data.evidence.url").value(containsString("X-Amz-Signature")))
			.andExpect(jsonPath("$.data.action").value(nullValue()));
		mockMvc.perform(get("/api/v1/admin/reports/{id}", 999_999L).header(HttpHeaders.AUTHORIZATION, adminBearer()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("REPORT_NOT_FOUND"));
	}

	@Test
	void 정상으로_처리하면_기각되고_대상은_그대로다() throws Exception {
		long reportId = submitAndGetId(body("POST", postId, "FALSE_INFO", null));

		handle(reportId, "NONE", "문제 없음")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("REJECTED"))
			.andExpect(jsonPath("$.data.action").value("NONE"))
			.andExpect(jsonPath("$.data.adminMemo").value("문제 없음"))
			.andExpect(jsonPath("$.data.handledBy").value(admin))
			.andExpect(jsonPath("$.data.handledAt").exists());
		assertThat(postRepository.findById(postId).orElseThrow().getVisibility()).isEqualTo(PostVisibility.VISIBLE);
	}

	@Test
	void 게시글을_숨김_삭제로_처리하면_게시글에_조치된다() throws Exception {
		long hideReport = submitAndGetId(body("POST", postId, "FALSE_INFO", null));
		handle(hideReport, "HIDE", "숨김 처리합니다.")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("RESOLVED"))
			.andExpect(jsonPath("$.data.target.visibility").value("HIDDEN"));
		assertThat(postRepository.findById(postId).orElseThrow().getVisibility()).isEqualTo(PostVisibility.HIDDEN);

		Long deleteReport = saveReport(ReportTargetType.POST, postId);
		handle(deleteReport, "DELETE", null)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("RESOLVED"))
			.andExpect(jsonPath("$.data.target.deleted").value(true));
		assertThat(postRepository.findById(postId).orElseThrow().getDeletedAt()).isNotNull();
	}

	@Test
	void 업체를_숨김_삭제로_처리하면_업체에_조치된다() throws Exception {
		long hideReport = submitAndGetId(body("COMPANY", companyId, "FALSE_INFO", null));
		handle(hideReport, "HIDE", null).andExpect(status().isOk());
		assertThat(companyRepository.findById(companyId).orElseThrow().getVisibility())
			.isEqualTo(CompanyVisibility.HIDDEN);
		mockMvc.perform(get("/api/v1/companies/{id}", companyId)).andExpect(status().isNotFound());

		Long deleteReport = saveReport(ReportTargetType.COMPANY, companyId);
		handle(deleteReport, "DELETE", null)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.target.deleted").value(true));
		assertThat(companyRepository.findById(companyId).orElseThrow().getDeletedAt()).isNotNull();
	}

	@Test
	void 대상이_이미_숨김이거나_삭제됐으면_조치는_건너뛰고_신고만_처리한다() throws Exception {
		Long hideReport = saveReport(ReportTargetType.POST, postId);
		Long deleteReport = saveReport(ReportTargetType.POST, postId);
		hidePost(postId);

		handle(hideReport, "HIDE", null)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("RESOLVED"));

		Post post = postRepository.findById(postId).orElseThrow();
		post.delete(LocalDateTime.now());
		postRepository.save(post);
		handle(deleteReport, "DELETE", null)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("RESOLVED"))
			.andExpect(jsonPath("$.data.target.deleted").value(true));
	}

	@Test
	void 이미_처리한_신고는_다시_처리할_수_없다() throws Exception {
		long reportId = submitAndGetId(body("POST", postId, "FALSE_INFO", null));
		handle(reportId, "NONE", null).andExpect(status().isOk());

		handle(reportId, "DELETE", null)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REPORT_ALREADY_HANDLED"));
		assertThat(postRepository.findById(postId).orElseThrow().getDeletedAt()).isNull();
		handle(999_999L, "NONE", null)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("REPORT_NOT_FOUND"));
	}

	@Test
	void 같은_신고를_동시에_두_번_보내도_한_건만_저장된다() throws Exception {
		String body = body("POST", postId, "FALSE_INFO", null);

		CompletableFuture<Integer> first = CompletableFuture.supplyAsync(() -> submitStatus(body));
		CompletableFuture<Integer> second = CompletableFuture.supplyAsync(() -> submitStatus(body));

		assertThat(List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
			.containsExactlyInAnyOrder(201, 409);
		assertThat(reportRepository.count()).isEqualTo(1);
	}

	@Test
	void 내가_참여한_채팅방을_신고하면_상대가_신고_대상이_된다() throws Exception {
		Long chatRoomId = saveCompanyChat(reporter);

		long reportId = submitAndGetId(body("CHAT_ROOM", chatRoomId, "FALSE_INFO", null));

		assertThat(reportRepository.findById(reportId).orElseThrow().getTargetSnapshot())
			.isEqualTo("채팅 / 예시포장의 대화");
		mockMvc.perform(get("/api/v1/admin/reports/{id}", reportId).header(HttpHeaders.AUTHORIZATION, adminBearer()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.targetType").value("CHAT_ROOM"))
			.andExpect(jsonPath("$.data.target.ownerMemberId").value(owner))
			.andExpect(jsonPath("$.data.target.ownerName").value("최업체"))
			.andExpect(jsonPath("$.data.target.title").value("예시포장의 대화"))
			.andExpect(jsonPath("$.data.target.deleted").value(false));
	}

	@Test
	void 참여하지_않은_채팅방은_신고할_수_없다() throws Exception {
		Long chatRoomId = saveCompanyChat(writer);

		submit(reporter, body("CHAT_ROOM", chatRoomId, "FALSE_INFO", null))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("CHAT_ROOM_NOT_FOUND"));
		assertThat(reportRepository.count()).isZero();
	}

	@Test
	void 채팅방_신고는_정상으로만_처리할_수_있다() throws Exception {
		long reportId = submitAndGetId(body("CHAT_ROOM", saveCompanyChat(reporter), "ABUSE", null));

		for (String action : new String[] {"HIDE", "DELETE"}) {
			handle(reportId, action, null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.code").value("INVALID_REPORT_ACTION"));
		}
		handle(reportId, "NONE", "회원 관리에서 정지 처리")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("REJECTED"));
	}

	@Test
	void 관리자_API는_일반_회원이면_403_신고는_로그인하지_않으면_401이다() throws Exception {
		Long reportId = saveReport(ReportTargetType.POST, postId);

		mockMvc.perform(put("/api/v1/admin/reports/{id}/handle", reportId)
				.header(HttpHeaders.AUTHORIZATION, bearer(reporter))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"action\":\"DELETE\"}"))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/v1/admin/reports").header(HttpHeaders.AUTHORIZATION, bearer(reporter)))
			.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/v1/reports")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("POST", postId, "FALSE_INFO", null)))
			.andExpect(status().isUnauthorized());
		assertThat(postRepository.findById(postId).orElseThrow().getDeletedAt()).isNull();
	}

	private long submitAndGetId(String body) throws Exception {
		String response = submit(reporter, body)
			.andExpect(status().isCreated())
			.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(response, "$.data.reportId")).longValue();
	}

	/** 다른 스레드에서 신고할 때 쓴다 (CompletableFuture 안에서는 checked 예외를 던질 수 없다) */
	private int submitStatus(String body) {
		try {
			return submit(reporter, body).andReturn().getResponse().getStatus();
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private ResultActions submit(Long memberId, String body) throws Exception {
		return mockMvc.perform(post("/api/v1/reports")
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private ResultActions handle(Long reportId, String action, String memo) throws Exception {
		return mockMvc.perform(put("/api/v1/admin/reports/{id}/handle", reportId)
			.header(HttpHeaders.AUTHORIZATION, adminBearer())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"action\":\"%s\",\"adminMemo\":%s}".formatted(action,
				memo == null ? "null" : "\"" + memo + "\"")));
	}

	private String body(String targetType, Long targetId, String reason, Long fileId) {
		return """
			{"targetType":"%s","targetId":%d,"reason":%s,"content":"등록된 정보가 실제와 다릅니다.","evidenceFileId":%s}
			""".formatted(targetType, targetId, reason == null ? "null" : "\"" + reason + "\"", fileId);
	}

	/** 같은 대상에 신고를 여러 개 만들 때 (API는 처리 대기 중 중복을 막으므로 바로 저장한다) */
	private Long saveReport(ReportTargetType targetType, Long targetId) {
		return reportRepository.save(Report.submit(writer, targetType, targetId, "스냅샷", ReportReason.OTHER,
			"내용", null)).getReportId();
	}

	/** inquirer가 업체(예시포장)에 연 채팅방. 상대는 업체 주인(owner)이다 */
	private Long saveCompanyChat(Long inquirer) {
		Long chatRoomId = chatRoomRepository.save(ChatRoom.forCompany(companyId, inquirer)).getChatRoomId();
		chatParticipantRepository.save(ChatParticipant.join(chatRoomId, inquirer));
		chatParticipantRepository.save(ChatParticipant.join(chatRoomId, owner));
		return chatRoomId;
	}

	private void hidePost(Long id) {
		Post post = postRepository.findById(id).orElseThrow();
		post.changeVisibility(PostVisibility.HIDDEN);
		postRepository.save(post);
	}

	private String bearer(Long memberId) {
		return "Bearer " + jwtProvider.createAccessToken(memberId, "USER");
	}

	private String adminBearer() {
		return "Bearer " + jwtProvider.createAccessToken(admin, "ADMIN");
	}

	private Long saveMember(String email, String phone, String name, MemberType type) {
		return memberRepository.save(Member.signUp(email, "encoded", name, phone, type)).getMemberId();
	}

	private Long saveFile(Long uploaderId, FilePurpose purpose, String originalName) {
		String storageKey = purpose.getFolder() + "/" + uploaderId + "/" + UUID.randomUUID() + ".jpg";
		return fileRepository.save(File.register(uploaderId, originalName, storageKey, "image/jpeg", 1024))
			.getFileId();
	}
}
