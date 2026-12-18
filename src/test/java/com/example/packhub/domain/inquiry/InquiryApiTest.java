package com.example.packhub.domain.inquiry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.file.entity.File;
import com.example.packhub.domain.file.entity.FilePurpose;
import com.example.packhub.domain.file.repository.FileRepository;
import com.example.packhub.domain.inquiry.entity.Inquiry;
import com.example.packhub.domain.inquiry.entity.InquiryStatus;
import com.example.packhub.domain.inquiry.entity.InquiryType;
import com.example.packhub.domain.inquiry.repository.InquiryRepository;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.global.security.jwt.JwtProvider;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDateTime;
import java.util.UUID;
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

/** 1:1 문의: 작성 (13-4), 내 문의 내역·상세 (13-5), 관리자 조회·답변 (15-6) */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, InquiryApiTest.FakeS3Config.class})
class InquiryApiTest {

	/** 첨부파일 조회 URL은 서명만 계산하므로 AWS 키 없이도 돌도록 가짜 키를 쓴다 */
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
	private InquiryRepository inquiryRepository;

	@Autowired
	private FileRepository fileRepository;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private JwtProvider jwtProvider;

	private Long member;
	private Long other;
	private Long admin;

	@BeforeEach
	void setUp() {
		member = saveMember("inquiry-member@test.com", "01095300001", "김문의");
		other = saveMember("inquiry-other@test.com", "01095300002", "이다른");
		admin = saveMember("inquiry-admin@test.com", "01095300003", "관리자");
	}

	@AfterEach
	void cleanUp() {
		inquiryRepository.deleteAllInBatch();
		fileRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	@Test
	void 문의를_작성하면_답변_대기로_저장되고_내_상세에서_보인다() throws Exception {
		Long fileId = saveFile(member, FilePurpose.INQUIRY_ATTACHMENT, "결제화면.png");

		String body = create(member, body("PAYMENT", "contact@example.com", fileId, true))
			.andExpect(status().isCreated())
			.andReturn().getResponse().getContentAsString();
		long inquiryId = ((Number) JsonPath.read(body, "$.data.inquiryId")).longValue();

		Inquiry saved = inquiryRepository.findById(inquiryId).orElseThrow();
		assertThat(saved.getMemberId()).isEqualTo(member);
		assertThat(saved.getStatus()).isEqualTo(InquiryStatus.WAITING);
		assertThat(saved.getPrivacyAgreedAt()).isNotNull();

		mockMvc.perform(get("/api/v1/inquiries/{id}", inquiryId).header(HttpHeaders.AUTHORIZATION, bearer(member)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.inquiryType").value("PAYMENT"))
			.andExpect(jsonPath("$.data.replyEmail").value("contact@example.com"))
			.andExpect(jsonPath("$.data.title").value("결제 내역 문의"))
			.andExpect(jsonPath("$.data.content").value("결제 내역 확인 방법을 문의드립니다."))
			.andExpect(jsonPath("$.data.status").value("WAITING"))
			.andExpect(jsonPath("$.data.attachment.originalName").value("결제화면.png"))
			.andExpect(jsonPath("$.data.attachment.url").value(containsString("X-Amz-Signature")))
			.andExpect(jsonPath("$.data.answer").value(nullValue()));
	}

	@Test
	void 개인정보_확인을_하지_않으면_400이다() throws Exception {
		create(member, body("ACCOUNT", "contact@example.com", null, false))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("PRIVACY_AGREEMENT_REQUIRED"));
		create(member, body("ACCOUNT", "contact@example.com", null, null))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("PRIVACY_AGREEMENT_REQUIRED"));
		assertThat(inquiryRepository.count()).isZero();
	}

	@Test
	void 필수값이_없거나_이메일_형식이_틀리면_400이다() throws Exception {
		String[] bodies = {
			body(null, "contact@example.com", null, true),
			body("ACCOUNT", "not-an-email", null, true),
			body("ACCOUNT", "", null, true),
			"{\"inquiryType\":\"ACCOUNT\",\"replyEmail\":\"a@b.com\",\"title\":\"\",\"content\":\"내용\",\"privacyAgreed\":true}",
			"{\"inquiryType\":\"ACCOUNT\",\"replyEmail\":\"a@b.com\",\"title\":\"%s\",\"content\":\"내용\",\"privacyAgreed\":true}"
				.formatted("가".repeat(201))
		};
		for (String body : bodies) {
			create(member, body)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
		}
		assertThat(inquiryRepository.count()).isZero();
	}

	@Test
	void 남의_파일이나_다른_용도의_파일은_첨부할_수_없다() throws Exception {
		Long othersFile = saveFile(other, FilePurpose.INQUIRY_ATTACHMENT, "남의파일.png");
		Long postDocument = saveFile(member, FilePurpose.POST_DOCUMENT, "게시글.pdf");

		create(member, body("ACCOUNT", "a@b.com", othersFile, true))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("FILE_ACCESS_DENIED"));
		create(member, body("ACCOUNT", "a@b.com", postDocument, true))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("FILE_PURPOSE_MISMATCH"));
		assertThat(inquiryRepository.count()).isZero();
	}

	@Test
	void 내_문의_내역은_내_문의만_최신_순으로_나오고_상태로_거른다() throws Exception {
		Long first = saveInquiry(member, "첫 문의");
		saveInquiry(other, "남의 문의");
		Long second = saveInquiry(member, "두 번째 문의");
		Long answered = saveInquiry(member, "답변 받은 문의");
		answer(answered);

		mockMvc.perform(get("/api/v1/inquiries/me").header(HttpHeaders.AUTHORIZATION, bearer(member)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(3))
			.andExpect(jsonPath("$.data.page").value(1))
			.andExpect(jsonPath("$.data.size").value(10))
			.andExpect(jsonPath("$.data.content[0].inquiryId").value(answered))
			.andExpect(jsonPath("$.data.content[0].status").value("ANSWERED"))
			.andExpect(jsonPath("$.data.content[1].inquiryId").value(second))
			.andExpect(jsonPath("$.data.content[2].inquiryId").value(first))
			.andExpect(jsonPath("$.data.content[2].title").value("첫 문의"))
			.andExpect(jsonPath("$.data.content[2].createdAt").exists());

		mockMvc.perform(get("/api/v1/inquiries/me").param("status", "WAITING")
				.header(HttpHeaders.AUTHORIZATION, bearer(member)))
			.andExpect(jsonPath("$.data.totalElements").value(2))
			.andExpect(jsonPath("$.data.content[0].inquiryId").value(second));
	}

	@Test
	void 상세는_답변과_내_문의_중_이전_다음_글을_준다() throws Exception {
		Long older = saveInquiry(member, "예전 문의");
		saveInquiry(other, "남의 문의 1");
		Long current = saveInquiry(member, "지금 문의");
		saveInquiry(other, "남의 문의 2");
		Long newer = saveInquiry(member, "나중 문의");
		answer(current);

		mockMvc.perform(get("/api/v1/inquiries/{id}", current).header(HttpHeaders.AUTHORIZATION, bearer(member)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("ANSWERED"))
			.andExpect(jsonPath("$.data.answer.content").value("마이페이지에서 확인하실 수 있습니다."))
			.andExpect(jsonPath("$.data.answer.answeredAt").exists())
			.andExpect(jsonPath("$.data.attachment").value(nullValue()))
			.andExpect(jsonPath("$.data.previous.inquiryId").value(older))
			.andExpect(jsonPath("$.data.previous.title").value("예전 문의"))
			.andExpect(jsonPath("$.data.next.inquiryId").value(newer));

		mockMvc.perform(get("/api/v1/inquiries/{id}", older).header(HttpHeaders.AUTHORIZATION, bearer(member)))
			.andExpect(jsonPath("$.data.previous").value(nullValue()));
		mockMvc.perform(get("/api/v1/inquiries/{id}", newer).header(HttpHeaders.AUTHORIZATION, bearer(member)))
			.andExpect(jsonPath("$.data.next").value(nullValue()));
	}

	@Test
	void 남의_문의나_없는_문의는_404다() throws Exception {
		Long othersInquiry = saveInquiry(other, "남의 문의");

		for (long id : new long[] {othersInquiry, 999_999L}) {
			mockMvc.perform(get("/api/v1/inquiries/{id}", id).header(HttpHeaders.AUTHORIZATION, bearer(member)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.error.code").value("INQUIRY_NOT_FOUND"));
		}
	}

	@Test
	void 관리자는_전체_문의를_보고_상태와_검색어로_거른다() throws Exception {
		Long mine = saveInquiry(member, "회원정보 수정 방법");
		Long others = saveInquiry(other, "결제 문의");
		answer(others);

		mockMvc.perform(get("/api/v1/admin/inquiries").header(HttpHeaders.AUTHORIZATION, adminBearer()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(2))
			.andExpect(jsonPath("$.data.content[0].inquiryId").value(others))
			.andExpect(jsonPath("$.data.content[1].inquiryId").value(mine));
		mockMvc.perform(get("/api/v1/admin/inquiries").param("status", "WAITING")
				.header(HttpHeaders.AUTHORIZATION, adminBearer()))
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].inquiryId").value(mine));
		mockMvc.perform(get("/api/v1/admin/inquiries").param("keyword", "결제")
				.header(HttpHeaders.AUTHORIZATION, adminBearer()))
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].inquiryId").value(others));
	}

	@Test
	void 관리자가_답변을_저장하고_다시_저장하면_덮어쓴다() throws Exception {
		Long inquiryId = saveInquiry(member, "회원정보 수정 방법");

		mockMvc.perform(get("/api/v1/admin/inquiries/{id}", inquiryId).header(HttpHeaders.AUTHORIZATION, adminBearer()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.memberId").value(member))
			.andExpect(jsonPath("$.data.memberName").value("김문의"))
			.andExpect(jsonPath("$.data.replyEmail").value("contact@example.com"))
			.andExpect(jsonPath("$.data.answer").value(nullValue()));

		saveAnswer(inquiryId, "첫 답변")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("ANSWERED"))
			.andExpect(jsonPath("$.data.answer.content").value("첫 답변"))
			.andExpect(jsonPath("$.data.answeredBy").value(admin));
		saveAnswer(inquiryId, "고친 답변")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.answer.content").value("고친 답변"));

		mockMvc.perform(get("/api/v1/inquiries/{id}", inquiryId).header(HttpHeaders.AUTHORIZATION, bearer(member)))
			.andExpect(jsonPath("$.data.status").value("ANSWERED"))
			.andExpect(jsonPath("$.data.answer.content").value("고친 답변"));

		saveAnswer(inquiryId, " ")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
		saveAnswer(999_999L, "답변")
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("INQUIRY_NOT_FOUND"));
	}

	@Test
	void 관리자_API는_일반_회원이면_403_문의_API는_로그인하지_않으면_401이다() throws Exception {
		Long inquiryId = saveInquiry(member, "문의");

		mockMvc.perform(put("/api/v1/admin/inquiries/{id}/answer", inquiryId)
				.header(HttpHeaders.AUTHORIZATION, bearer(member))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"answerContent\":\"답변\"}"))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/v1/admin/inquiries").header(HttpHeaders.AUTHORIZATION, bearer(member)))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/v1/inquiries/me"))
			.andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/v1/inquiries")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("ACCOUNT", "a@b.com", null, true)))
			.andExpect(status().isUnauthorized());
	}

	private ResultActions create(Long memberId, String body) throws Exception {
		return mockMvc.perform(post("/api/v1/inquiries")
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private ResultActions saveAnswer(Long inquiryId, String answerContent) throws Exception {
		return mockMvc.perform(put("/api/v1/admin/inquiries/{id}/answer", inquiryId)
			.header(HttpHeaders.AUTHORIZATION, adminBearer())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"answerContent\":\"%s\"}".formatted(answerContent)));
	}

	private String body(String inquiryType, String replyEmail, Long fileId, Boolean privacyAgreed) {
		return """
			{"inquiryType":%s,"replyEmail":"%s","title":"결제 내역 문의","content":"결제 내역 확인 방법을 문의드립니다.",
			 "attachmentFileId":%s,"privacyAgreed":%s}
			""".formatted(inquiryType == null ? "null" : "\"" + inquiryType + "\"", replyEmail, fileId, privacyAgreed);
	}

	private void answer(Long inquiryId) {
		Inquiry inquiry = inquiryRepository.findById(inquiryId).orElseThrow();
		inquiry.answer(admin, "마이페이지에서 확인하실 수 있습니다.", LocalDateTime.now());
		inquiryRepository.save(inquiry);
	}

	private String bearer(Long memberId) {
		return "Bearer " + jwtProvider.createAccessToken(memberId, "USER");
	}

	private String adminBearer() {
		return "Bearer " + jwtProvider.createAccessToken(admin, "ADMIN");
	}

	private Long saveInquiry(Long memberId, String title) {
		return inquiryRepository.save(Inquiry.write(memberId, InquiryType.ACCOUNT, "contact@example.com", title,
			"문의 내용", null, LocalDateTime.now())).getInquiryId();
	}

	private Long saveMember(String email, String phone, String name) {
		return memberRepository.save(Member.signUp(email, "encoded", name, phone, MemberType.GENERAL)).getMemberId();
	}

	private Long saveFile(Long uploaderId, FilePurpose purpose, String originalName) {
		String storageKey = purpose.getFolder() + "/" + uploaderId + "/" + UUID.randomUUID() + ".png";
		return fileRepository.save(File.register(uploaderId, originalName, storageKey, "image/png", 1024))
			.getFileId();
	}
}
