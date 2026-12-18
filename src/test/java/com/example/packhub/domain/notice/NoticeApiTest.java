package com.example.packhub.domain.notice;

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
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.notice.entity.Notice;
import com.example.packhub.domain.notice.entity.NoticeStatus;
import com.example.packhub.domain.notice.repository.NoticeRepository;
import com.example.packhub.global.security.jwt.JwtProvider;
import com.jayway.jsonpath.JsonPath;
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

/** 공지사항: 사용자 목록·상세 (13-2), 관리자 작성·수정·조회 (15-8) */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, NoticeApiTest.FakeS3Config.class})
class NoticeApiTest {

	/** 첨부파일 내려받기 URL은 서명만 계산하므로 AWS 키 없이도 돌도록 가짜 키를 쓴다 */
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
	private NoticeRepository noticeRepository;

	@Autowired
	private FileRepository fileRepository;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private JwtProvider jwtProvider;

	private Long admin;
	private Long otherAdmin;
	private Long user;

	@BeforeEach
	void setUp() {
		admin = saveMember("notice-admin@test.com", "01095200001");
		otherAdmin = saveMember("notice-admin2@test.com", "01095200002");
		user = saveMember("notice-user@test.com", "01095200003");
	}

	@AfterEach
	void cleanUp() {
		noticeRepository.deleteAllInBatch();
		fileRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	@Test
	void 목록은_게시된_공지만_중요_공지_먼저_그다음_최신_순이다() throws Exception {
		Long first = saveNotice("첫 공지", NoticeStatus.PUBLISHED, false);
		Long important = saveNotice("점검 안내", NoticeStatus.PUBLISHED, true);
		saveNotice("숨긴 공지", NoticeStatus.HIDDEN, true);
		Long latest = saveNotice("최신 공지", NoticeStatus.PUBLISHED, false);

		mockMvc.perform(get("/api/v1/notices"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(3))
			.andExpect(jsonPath("$.data.page").value(1))
			.andExpect(jsonPath("$.data.size").value(10))
			.andExpect(jsonPath("$.data.content[0].noticeId").value(important))
			.andExpect(jsonPath("$.data.content[0].important").value(true))
			.andExpect(jsonPath("$.data.content[1].noticeId").value(latest))
			.andExpect(jsonPath("$.data.content[1].important").value(false))
			.andExpect(jsonPath("$.data.content[2].noticeId").value(first))
			.andExpect(jsonPath("$.data.content[2].title").value("첫 공지"))
			.andExpect(jsonPath("$.data.content[2].createdAt").exists());
	}

	@Test
	void 검색어는_제목이나_내용에_포함되면_찾고_페이지를_나눈다() throws Exception {
		saveNotice("결제 안내", NoticeStatus.PUBLISHED, false);
		Notice byContent = noticeRepository.save(
			Notice.write(admin, "구독 안내", "결제 수단을 바꾸는 방법", NoticeStatus.PUBLISHED, false, null));
		saveNotice("점검 안내", NoticeStatus.PUBLISHED, false);
		saveNotice("100% 할인", NoticeStatus.PUBLISHED, false);

		mockMvc.perform(get("/api/v1/notices").param("keyword", "결제").param("size", "1"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(2))
			.andExpect(jsonPath("$.data.totalPages").value(2))
			.andExpect(jsonPath("$.data.content.length()").value(1))
			.andExpect(jsonPath("$.data.content[0].noticeId").value(byContent.getNoticeId()));
		mockMvc.perform(get("/api/v1/notices").param("keyword", "0%"))
			.andExpect(jsonPath("$.data.totalElements").value(1));
		mockMvc.perform(get("/api/v1/notices").param("size", "51"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void 상세는_첨부파일과_숨긴_공지를_건너뛴_이전_다음_글을_준다() throws Exception {
		Long older = saveNotice("결제 및 구독 안내", NoticeStatus.PUBLISHED, false);
		saveNotice("숨긴 공지 1", NoticeStatus.HIDDEN, false);
		Long fileId = saveFile(admin, FilePurpose.NOTICE_ATTACHMENT, "이용안내.pdf");
		Long current = noticeRepository.save(Notice.write(admin, "서비스 이용 안내", "본문", NoticeStatus.PUBLISHED,
			true, fileId)).getNoticeId();
		saveNotice("숨긴 공지 2", NoticeStatus.HIDDEN, false);
		Long newer = saveNotice("시스템 점검 안내", NoticeStatus.PUBLISHED, false);

		mockMvc.perform(get("/api/v1/notices/{id}", current))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.title").value("서비스 이용 안내"))
			.andExpect(jsonPath("$.data.content").value("본문"))
			.andExpect(jsonPath("$.data.important").value(true))
			.andExpect(jsonPath("$.data.attachment.fileId").value(fileId))
			.andExpect(jsonPath("$.data.attachment.originalName").value("이용안내.pdf"))
			.andExpect(jsonPath("$.data.attachment.downloadUrl")
				.value(containsString("response-content-disposition=attachment")))
			.andExpect(jsonPath("$.data.previous.noticeId").value(older))
			.andExpect(jsonPath("$.data.previous.title").value("결제 및 구독 안내"))
			.andExpect(jsonPath("$.data.next.noticeId").value(newer))
			.andExpect(jsonPath("$.data.next.title").value("시스템 점검 안내"));

		mockMvc.perform(get("/api/v1/notices/{id}", older))
			.andExpect(jsonPath("$.data.previous").value(nullValue()))
			.andExpect(jsonPath("$.data.attachment").value(nullValue()));
		mockMvc.perform(get("/api/v1/notices/{id}", newer))
			.andExpect(jsonPath("$.data.next").value(nullValue()));
	}

	@Test
	void 숨긴_공지나_없는_공지는_404다() throws Exception {
		Long hidden = saveNotice("숨긴 공지", NoticeStatus.HIDDEN, false);

		for (long id : new long[] {hidden, 999_999L}) {
			mockMvc.perform(get("/api/v1/notices/{id}", id))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.error.code").value("NOTICE_NOT_FOUND"));
		}
	}

	@Test
	void 관리자가_작성한_공지가_사용자_목록과_상세에_보인다() throws Exception {
		Long fileId = saveFile(admin, FilePurpose.NOTICE_ATTACHMENT, "안내.pdf");

		String body = create(admin, """
			{"title":"새 공지","content":"공지 본문","status":"PUBLISHED","important":true,"attachmentFileId":%d}
			""".formatted(fileId))
			.andExpect(status().isCreated())
			.andReturn().getResponse().getContentAsString();
		long noticeId = ((Number) JsonPath.read(body, "$.data.noticeId")).longValue();

		Notice saved = noticeRepository.findById(noticeId).orElseThrow();
		assertThat(saved.getAuthorId()).isEqualTo(admin);
		assertThat(saved.isImportant()).isTrue();
		assertThat(saved.getAttachmentFileId()).isEqualTo(fileId);

		mockMvc.perform(get("/api/v1/notices/{id}", noticeId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.attachment.originalName").value("안내.pdf"));
	}

	@Test
	void important를_보내지_않으면_중요_공지가_아니다() throws Exception {
		String body = create(admin, """
			{"title":"새 공지","content":"공지 본문","status":"HIDDEN"}
			""")
			.andExpect(status().isCreated())
			.andReturn().getResponse().getContentAsString();
		long noticeId = ((Number) JsonPath.read(body, "$.data.noticeId")).longValue();

		Notice saved = noticeRepository.findById(noticeId).orElseThrow();
		assertThat(saved.isImportant()).isFalse();
		assertThat(saved.getStatus()).isEqualTo(NoticeStatus.HIDDEN);
		assertThat(saved.getAttachmentFileId()).isNull();
	}

	@Test
	void 관리자_목록과_상세는_숨긴_공지도_보이고_상태로_거를_수_있다() throws Exception {
		Long published = saveNotice("게시 공지", NoticeStatus.PUBLISHED, true);
		Long hidden = saveNotice("숨긴 공지", NoticeStatus.HIDDEN, false);

		mockMvc.perform(get("/api/v1/admin/notices").header(HttpHeaders.AUTHORIZATION, adminBearer(admin)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(2))
			.andExpect(jsonPath("$.data.content[0].noticeId").value(hidden))
			.andExpect(jsonPath("$.data.content[0].status").value("HIDDEN"))
			.andExpect(jsonPath("$.data.content[1].noticeId").value(published))
			.andExpect(jsonPath("$.data.content[1].important").value(true));
		mockMvc.perform(get("/api/v1/admin/notices").param("status", "PUBLISHED")
				.header(HttpHeaders.AUTHORIZATION, adminBearer(admin)))
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].noticeId").value(published));

		mockMvc.perform(get("/api/v1/admin/notices/{id}", hidden).header(HttpHeaders.AUTHORIZATION, adminBearer(admin)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.title").value("숨긴 공지"))
			.andExpect(jsonPath("$.data.content").value("본문"))
			.andExpect(jsonPath("$.data.status").value("HIDDEN"))
			.andExpect(jsonPath("$.data.authorId").value(admin));
		mockMvc.perform(get("/api/v1/admin/notices/{id}", 999_999L)
				.header(HttpHeaders.AUTHORIZATION, adminBearer(admin)))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("NOTICE_NOT_FOUND"));
	}

	@Test
	void 수정하면_전체가_바뀌고_작성자는_그대로다() throws Exception {
		Long fileId = saveFile(admin, FilePurpose.NOTICE_ATTACHMENT, "안내.pdf");
		Long noticeId = noticeRepository.save(Notice.write(admin, "원래 제목", "원래 본문", NoticeStatus.PUBLISHED,
			true, fileId)).getNoticeId();

		update(otherAdmin, noticeId, """
			{"title":"바뀐 제목","content":"바뀐 본문","status":"HIDDEN","important":false,"attachmentFileId":null}
			""")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.title").value("바뀐 제목"))
			.andExpect(jsonPath("$.data.status").value("HIDDEN"))
			.andExpect(jsonPath("$.data.important").value(false))
			.andExpect(jsonPath("$.data.attachment").value(nullValue()))
			.andExpect(jsonPath("$.data.authorId").value(admin));

		mockMvc.perform(get("/api/v1/notices/{id}", noticeId)).andExpect(status().isNotFound());
		update(admin, 999_999L, """
			{"title":"제목","content":"본문","status":"PUBLISHED"}
			""")
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("NOTICE_NOT_FOUND"));
	}

	@Test
	void 첨부파일을_그대로_두면_다른_관리자가_올린_파일이어도_수정할_수_있다() throws Exception {
		Long fileId = saveFile(admin, FilePurpose.NOTICE_ATTACHMENT, "안내.pdf");
		Long noticeId = noticeRepository.save(Notice.write(admin, "제목", "본문", NoticeStatus.PUBLISHED, false,
			fileId)).getNoticeId();

		update(otherAdmin, noticeId, """
			{"title":"제목 수정","content":"본문","status":"PUBLISHED","attachmentFileId":%d}
			""".formatted(fileId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.attachment.fileId").value(fileId));
	}

	@Test
	void 남의_파일이나_다른_용도의_파일은_첨부할_수_없다() throws Exception {
		Long othersFile = saveFile(otherAdmin, FilePurpose.NOTICE_ATTACHMENT, "남의파일.pdf");
		Long postDocument = saveFile(admin, FilePurpose.POST_DOCUMENT, "게시글.pdf");
		Long noticeId = saveNotice("제목", NoticeStatus.PUBLISHED, false);

		create(admin, saveBody(othersFile))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("FILE_ACCESS_DENIED"));
		create(admin, saveBody(postDocument))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("FILE_PURPOSE_MISMATCH"));
		update(admin, noticeId, saveBody(othersFile))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("FILE_ACCESS_DENIED"));
		create(admin, saveBody(999_999L))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("FILE_NOT_FOUND"));
		assertThat(noticeRepository.count()).isEqualTo(1);
	}

	@Test
	void 제목_내용_상태가_비었거나_제목이_200자를_넘으면_400이다() throws Exception {
		String[] bodies = {
			"{\"title\":\"\",\"content\":\"본문\",\"status\":\"PUBLISHED\"}",
			"{\"title\":\"제목\",\"content\":\" \",\"status\":\"PUBLISHED\"}",
			"{\"title\":\"제목\",\"content\":\"본문\"}",
			"{\"title\":\"%s\",\"content\":\"본문\",\"status\":\"PUBLISHED\"}".formatted("가".repeat(201))
		};
		for (String body : bodies) {
			create(admin, body)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
		}
		create(admin, "{\"title\":\"%s\",\"content\":\"본문\",\"status\":\"PUBLISHED\"}".formatted("가".repeat(200)))
			.andExpect(status().isCreated());
	}

	@Test
	void 관리자_API는_일반_회원이면_403_로그인하지_않으면_401이다() throws Exception {
		mockMvc.perform(post("/api/v1/admin/notices")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(user, "USER"))
				.contentType(MediaType.APPLICATION_JSON)
				.content(saveBody(null)))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/v1/admin/notices"))
			.andExpect(status().isUnauthorized());
		assertThat(noticeRepository.count()).isZero();
	}

	private ResultActions create(Long adminId, String body) throws Exception {
		return mockMvc.perform(post("/api/v1/admin/notices")
			.header(HttpHeaders.AUTHORIZATION, adminBearer(adminId))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private ResultActions update(Long adminId, Long noticeId, String body) throws Exception {
		return mockMvc.perform(put("/api/v1/admin/notices/{id}", noticeId)
			.header(HttpHeaders.AUTHORIZATION, adminBearer(adminId))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private String saveBody(Long attachmentFileId) {
		return """
			{"title":"제목","content":"본문","status":"PUBLISHED","attachmentFileId":%s}
			""".formatted(attachmentFileId);
	}

	private String adminBearer(Long adminId) {
		return "Bearer " + jwtProvider.createAccessToken(adminId, "ADMIN");
	}

	private Long saveNotice(String title, NoticeStatus status, boolean important) {
		return noticeRepository.save(Notice.write(admin, title, "본문", status, important, null)).getNoticeId();
	}

	private Long saveMember(String email, String phone) {
		return memberRepository.save(Member.signUp(email, "encoded", "테스트", phone, MemberType.GENERAL))
			.getMemberId();
	}

	private Long saveFile(Long uploaderId, FilePurpose purpose, String originalName) {
		String storageKey = purpose.getFolder() + "/" + uploaderId + "/" + UUID.randomUUID() + ".pdf";
		return fileRepository.save(File.register(uploaderId, originalName, storageKey, "application/pdf", 1024))
			.getFileId();
	}
}
