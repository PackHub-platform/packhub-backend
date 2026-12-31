package com.example.packhub.domain.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.chat.dto.ChatRoomReference;
import com.example.packhub.domain.chat.entity.ChatParticipant;
import com.example.packhub.domain.chat.repository.ChatMessageRepository;
import com.example.packhub.domain.chat.repository.ChatParticipantRepository;
import com.example.packhub.domain.chat.repository.ChatRoomRepository;
import com.example.packhub.domain.chat.service.ChatModerationService;
import com.example.packhub.domain.chat.service.ChatRoomService;
import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.company.repository.CompanyRepository;
import com.example.packhub.domain.file.entity.File;
import com.example.packhub.domain.file.repository.FileRepository;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostType;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.domain.post.service.PostModerationService;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import com.example.packhub.global.security.jwt.JwtProvider;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * 채팅 폴링 API (12-1 ~ 12-4). 요청이 실제로 커밋되므로 테스트마다 데이터를 직접 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ChatApiTest.FakeS3Config.class})
class ChatApiTest {

	/** 파일 메시지의 조회 주소는 서명 계산만 하므로 AWS 키가 없는 PC에서도 돌도록 가짜 키를 쓴다 */
	@TestConfiguration(proxyBeanMethods = false)
	static class FakeS3Config {

		@Bean
		@Primary
		S3Presigner fakeS3Presigner() {
			return S3Presigner.builder()
				.region(software.amazon.awssdk.regions.Region.AP_NORTHEAST_2)
				.credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
				.build();
		}
	}

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ChatRoomRepository chatRoomRepository;

	@Autowired
	private ChatParticipantRepository chatParticipantRepository;

	@Autowired
	private ChatMessageRepository chatMessageRepository;

	@Autowired
	private ChatModerationService chatModerationService;

	@Autowired
	private PostRepository postRepository;

	@Autowired
	private PostModerationService postModerationService;

	@Autowired
	private CompanyRepository companyRepository;

	@Autowired
	private FileRepository fileRepository;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private JwtProvider jwtProvider;

	@Autowired
	private ChatRoomService chatRoomService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PlatformTransactionManager transactionManager;

	/** 업체를 등록한 기업회원. 글 작성자이자 업체 주인 */
	private Long owner;
	private Long ownerCompanyId;
	/** 채팅하기를 누르는 일반회원 */
	private Long inquirer;
	/** 방과 상관없는 회원 */
	private Long stranger;
	private Long postId;

	@BeforeEach
	void setUp() {
		owner = saveMember("chat-owner@test.com", "010-9700-0001", "최유성", MemberType.COMPANY);
		inquirer = saveMember("chat-inquirer@test.com", "010-9700-0002", "김문의", MemberType.GENERAL);
		stranger = saveMember("chat-stranger@test.com", "010-9700-0003", "박남", MemberType.GENERAL);
		ownerCompanyId = saveCompany(owner);
		postId = savePost(owner, "지퍼파우치 제작");
	}

	@AfterEach
	void cleanUp() {
		chatMessageRepository.deleteAllInBatch();
		chatParticipantRepository.deleteAllInBatch();
		chatRoomRepository.deleteAllInBatch();
		postRepository.deleteAllInBatch();
		companyRepository.deleteAllInBatch();
		fileRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	// ---------- 채팅하기 (12-3) ----------

	@Test
	void 글에서_채팅하기를_누르면_방과_안내_메시지가_생기고_다시_누르면_같은_방이_열린다() throws Exception {
		open(inquirer, "{\"postId\": " + postId + "}")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.created").value(true));
		Long roomId = chatRoomRepository.findByPostIdAndInquirerId(postId, inquirer).orElseThrow().getChatRoomId();

		open(inquirer, "{\"postId\": " + postId + "}")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.chatRoomId").value(roomId))
			.andExpect(jsonPath("$.data.created").value(false));
		assertThat(chatRoomRepository.count()).isEqualTo(1);

		mockMvc.perform(get("/api/v1/chat-rooms/{id}/messages", roomId).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.messages[0].messageType").value("SYSTEM"))
			.andExpect(jsonPath("$.data.messages[0].content").value("대화가 시작되었습니다."))
			.andExpect(jsonPath("$.data.messages[0].senderId").value(nullValue()));
	}

	@Test
	void 업체에서도_채팅을_시작할_수_있고_목록에_업체명이_나온다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"companyId\": " + ownerCompanyId + "}"));

		mockMvc.perform(get("/api/v1/chat-rooms").header(HttpHeaders.AUTHORIZATION, bearer(inquirer)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content[0].chatRoomId").value(roomId))
			.andExpect(jsonPath("$.data.content[0].contextType").value("COMPANY"))
			.andExpect(jsonPath("$.data.content[0].companyName").value("예시포장"))
			.andExpect(jsonPath("$.data.content[0].postId").value(nullValue()))
			// 상대가 업체를 등록했으면 업체명으로 보인다
			.andExpect(jsonPath("$.data.content[0].opponent.name").value("예시포장"))
			.andExpect(jsonPath("$.data.content[0].opponent.memberId").value(owner));
	}

	@Test
	void 내_글이나_내_업체에는_채팅을_시작할_수_없다() throws Exception {
		open(owner, "{\"postId\": " + postId + "}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("CHAT_WITH_SELF_NOT_ALLOWED"));
		open(owner, "{\"companyId\": " + ownerCompanyId + "}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("CHAT_WITH_SELF_NOT_ALLOWED"));
	}

	@Test
	void 대상을_하나만_보내지_않거나_숨긴_글이면_시작할_수_없다() throws Exception {
		open(inquirer, "{}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
		open(inquirer, "{\"postId\": " + postId + ", \"companyId\": " + ownerCompanyId + "}")
			.andExpect(status().isBadRequest());
		postModerationService.hide(postId);
		open(inquirer, "{\"postId\": " + postId + "}")
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("POST_NOT_FOUND"));
		open(inquirer, "{\"companyId\": 999999}")
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("COMPANY_NOT_FOUND"));
	}

	@Test
	void 로그인하지_않으면_401이다() throws Exception {
		mockMvc.perform(get("/api/v1/chat-rooms")).andExpect(status().isUnauthorized());
	}

	// ---------- 보내기·폴링 (12-4) ----------

	@Test
	void 보낸_메시지는_상대_목록에_안_읽은_수로_보이고_상대가_받으면_읽음이_된다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));
		send(inquirer, roomId, "{\"content\": \"  샘플 제작 일정 문의드립니다.  \"}")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.messageType").value("TEXT"))
			.andExpect(jsonPath("$.data.content").value("샘플 제작 일정 문의드립니다."))
			.andExpect(jsonPath("$.data.mine").value(true));
		Long lastId = sentId(send(inquirer, roomId, "{\"content\": \"수량은 5만 매입니다.\"}"));

		// 안내 메시지와 내가 보낸 메시지는 세지 않는다
		rooms(inquirer).andExpect(jsonPath("$.data.content[0].unreadCount").value(0));
		rooms(owner)
			.andExpect(jsonPath("$.data.content[0].unreadCount").value(2))
			.andExpect(jsonPath("$.data.content[0].lastMessagePreview").value("수량은 5만 매입니다."))
			.andExpect(jsonPath("$.data.content[0].postType").value("REQUEST"))
			.andExpect(jsonPath("$.data.content[0].postTitle").value("지퍼파우치 제작"))
			.andExpect(jsonPath("$.data.content[0].opponent.name").value("김문의"));

		// 상대가 아직 안 읽었으면 읽음 위치가 없다
		mockMvc.perform(get("/api/v1/chat-rooms/{id}", roomId).header(HttpHeaders.AUTHORIZATION, bearer(inquirer)))
			.andExpect(jsonPath("$.data.opponentLastReadMessageId").value(nullValue()));

		messages(owner, roomId, null)
			.andExpect(jsonPath("$.data.messages.length()").value(3))
			.andExpect(jsonPath("$.data.messages[2].chatMessageId").value(lastId))
			.andExpect(jsonPath("$.data.messages[2].mine").value(false))
			.andExpect(jsonPath("$.data.hasMore").value(false));

		rooms(owner).andExpect(jsonPath("$.data.content[0].unreadCount").value(0));
		mockMvc.perform(get("/api/v1/chat-rooms/{id}", roomId).header(HttpHeaders.AUTHORIZATION, bearer(inquirer)))
			.andExpect(jsonPath("$.data.opponentLastReadMessageId").value(lastId));
	}

	@Test
	void 내가_보내도_아직_받지_않은_상대_메시지는_읽음이_되지_않는다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));
		Long ownerMessage = sentId(send(owner, roomId, "{\"content\": \"자료 보내 주세요.\"}"));
		// 문의자는 아직 받아 가지 않은 채 더 뒤 번호의 메시지를 보낸다
		send(inquirer, roomId, "{\"content\": \"네 확인할게요.\"}");

		rooms(inquirer).andExpect(jsonPath("$.data.content[0].unreadCount").value(1));
		mockMvc.perform(get("/api/v1/chat-rooms/{id}", roomId).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
			.andExpect(jsonPath("$.data.opponentLastReadMessageId").value(nullValue()));
		assertThat(ownerMessage).isNotNull();
	}

	@Test
	void 지난_메시지를_불러와도_읽음_위치가_뒤로_가지_않고_설정을_바꿔도_그대로다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));
		Long first = sentId(send(owner, roomId, "{\"content\": \"1\"}"));
		Long last = sentId(send(owner, roomId, "{\"content\": \"2\"}"));

		messages(inquirer, roomId, null);
		mockMvc.perform(get("/api/v1/chat-rooms/{id}/messages", roomId).param("before", String.valueOf(last))
			.header(HttpHeaders.AUTHORIZATION, bearer(inquirer)));
		mockMvc.perform(patch("/api/v1/chat-rooms/{id}/settings", roomId)
			.header(HttpHeaders.AUTHORIZATION, bearer(inquirer))
			.contentType(MediaType.APPLICATION_JSON).content("{\"notificationEnabled\": false}"));

		mockMvc.perform(get("/api/v1/chat-rooms/{id}", roomId).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
			.andExpect(jsonPath("$.data.opponentLastReadMessageId").value(last));
		assertThat(first).isLessThan(last);
	}

	@Test
	void after로_부르면_그_뒤에_온_새_메시지만_온다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));
		Long first = sentId(send(inquirer, roomId, "{\"content\": \"첫 메시지\"}"));

		messages(owner, roomId, first).andExpect(jsonPath("$.data.messages.length()").value(0));

		Long reply = sentId(send(owner, roomId, "{\"content\": \"확인했습니다.\"}"));
		Long second = sentId(send(owner, roomId, "{\"content\": \"자료 보내 주세요.\"}"));
		messages(inquirer, roomId, first)
			.andExpect(jsonPath("$.data.messages[*].chatMessageId").value(contains(reply.intValue(), second.intValue())))
			.andExpect(jsonPath("$.data.messages[0].senderId").value(owner));
	}

	@Test
	void before로_지난_메시지를_오래된_것부터_받고_hasMore로_더_있는지_안다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));
		Long m1 = sentId(send(inquirer, roomId, "{\"content\": \"1\"}"));
		Long m2 = sentId(send(inquirer, roomId, "{\"content\": \"2\"}"));
		Long m3 = sentId(send(inquirer, roomId, "{\"content\": \"3\"}"));
		Long m4 = sentId(send(inquirer, roomId, "{\"content\": \"4\"}"));

		mockMvc.perform(get("/api/v1/chat-rooms/{id}/messages", roomId).param("size", "2")
				.header(HttpHeaders.AUTHORIZATION, bearer(owner)))
			.andExpect(jsonPath("$.data.messages[*].chatMessageId").value(contains(m3.intValue(), m4.intValue())))
			.andExpect(jsonPath("$.data.hasMore").value(true));
		mockMvc.perform(get("/api/v1/chat-rooms/{id}/messages", roomId).param("size", "2")
				.param("before", String.valueOf(m3)).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
			.andExpect(jsonPath("$.data.messages[*].chatMessageId").value(contains(m1.intValue(), m2.intValue())));
		mockMvc.perform(get("/api/v1/chat-rooms/{id}/messages", roomId).param("after", "1").param("before", "9")
				.header(HttpHeaders.AUTHORIZATION, bearer(owner)))
			.andExpect(status().isBadRequest());
	}

	@Test
	void 파일_메시지는_chat_file로_올린_내_파일만_보낼_수_있다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));
		Long chatFile = saveFile(inquirer, "chat-file", "사양자료.pdf");
		Long postImage = saveFile(inquirer, "post-image", "사진.png");
		Long othersFile = saveFile(owner, "chat-file", "남의자료.pdf");
		String key = fileRepository.findById(chatFile).orElseThrow().getStorageKey();

		send(inquirer, roomId, "{\"fileId\": " + chatFile + "}")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.messageType").value("FILE"))
			.andExpect(jsonPath("$.data.content").value(nullValue()))
			.andExpect(jsonPath("$.data.file.originalName").value("사양자료.pdf"))
			.andExpect(jsonPath("$.data.file.sizeBytes").value(1024))
			.andExpect(jsonPath("$.data.file.url").value(containsString(key)));
		rooms(owner).andExpect(jsonPath("$.data.content[0].lastMessagePreview").value("파일: 사양자료.pdf"));
		messages(owner, roomId, null).andExpect(jsonPath("$.data.messages[1].file.url").value(containsString(key)));

		send(inquirer, roomId, "{\"fileId\": " + postImage + "}")
			.andExpect(jsonPath("$.error.code").value("FILE_PURPOSE_MISMATCH"));
		send(inquirer, roomId, "{\"fileId\": " + othersFile + "}")
			.andExpect(jsonPath("$.error.code").value("FILE_ACCESS_DENIED"));
		send(inquirer, roomId, "{\"content\": \"글자\", \"fileId\": " + chatFile + "}")
			.andExpect(status().isBadRequest());
		send(inquirer, roomId, "{\"content\": \"   \"}")
			.andExpect(status().isBadRequest());
	}

	@Test
	void 참여하지_않은_방은_보이지_않는다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));

		messages(stranger, roomId, null).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("CHAT_ROOM_NOT_FOUND"));
		send(stranger, roomId, "{\"content\": \"끼어들기\"}").andExpect(status().isNotFound());
		mockMvc.perform(get("/api/v1/chat-rooms/{id}", roomId).header(HttpHeaders.AUTHORIZATION, bearer(stranger)))
			.andExpect(status().isNotFound());
		rooms(stranger).andExpect(jsonPath("$.data.content.length()").value(0));
	}

	// ---------- 목록 검색·설정 (12-1, 12-2) ----------

	@Test
	void 대화_검색은_글_제목과_상대_이름_업체명에서_찾는다() throws Exception {
		Long other = savePost(owner, "연포장 인쇄 업체를 찾습니다");
		Long pouchRoom = openedId(open(inquirer, "{\"postId\": " + postId + "}"));
		Long printRoom = openedId(open(inquirer, "{\"postId\": " + other + "}"));

		mockMvc.perform(get("/api/v1/chat-rooms").param("keyword", "파우치")
				.header(HttpHeaders.AUTHORIZATION, bearer(inquirer)))
			.andExpect(jsonPath("$.data.content[*].chatRoomId").value(contains(pouchRoom.intValue())));
		mockMvc.perform(get("/api/v1/chat-rooms").param("keyword", "예시")
				.header(HttpHeaders.AUTHORIZATION, bearer(inquirer)))
			.andExpect(jsonPath("$.data.content.length()").value(2));
		mockMvc.perform(get("/api/v1/chat-rooms").param("keyword", "김문")
				.header(HttpHeaders.AUTHORIZATION, bearer(owner)))
			.andExpect(jsonPath("$.data.content.length()").value(2));
		// 최근에 메시지가 온 방이 위로 온다
		send(inquirer, pouchRoom, "{\"content\": \"올려 주세요\"}");
		rooms(inquirer).andExpect(jsonPath("$.data.content[*].chatRoomId")
			.value(contains(pouchRoom.intValue(), printRoom.intValue())));
	}

	@Test
	void 서비스로_거르면_그_서비스의_방만_나오고_전체_개수도_맞는다() throws Exception {
		Long company = openedId(open(inquirer, "{\"companyId\": " + ownerCompanyId + "}"));
		Long request = openedId(open(inquirer, "{\"postId\": " + postId + "}"));
		Long outsourcing = openRoomOf(PostType.OUTSOURCING);
		Long jobOffer = openRoomOf(PostType.JOB_OFFER);
		Long jobSeek = openRoomOf(PostType.JOB_SEEK);
		Long tradeSell = openRoomOf(PostType.TRADE_SELL);
		Long tradeBuy = openRoomOf(PostType.TRADE_BUY);

		expectRooms("COMPANY", company);
		expectRooms("REQUEST", request);
		expectRooms("OUTSOURCING", outsourcing);
		expectRooms("JOB", jobSeek, jobOffer);
		expectRooms("TRADE", tradeBuy, tradeSell);
		rooms(inquirer).andExpect(jsonPath("$.data.totalElements").value(7));

		// 페이지로 나눠도 전체 개수는 거른 결과 기준이다
		roomsOf("JOB", "size", "1")
			.andExpect(jsonPath("$.data.content[*].chatRoomId").value(contains(jobSeek.intValue())))
			.andExpect(jsonPath("$.data.totalElements").value(2));
		// 검색어와 같이 쓸 수 있다
		roomsOf("REQUEST", "keyword", "지퍼").andExpect(jsonPath("$.data.totalElements").value(1));
		roomsOf("TRADE", "keyword", "지퍼").andExpect(jsonPath("$.data.totalElements").value(0));
		// 글이 삭제돼도 그 글의 종류로 거른다
		postModerationService.delete(postId);
		expectRooms("REQUEST", request);

		roomsOf("UNKNOWN", "page", "1").andExpect(status().isBadRequest());
	}

	@Test
	void 안_읽은_대화방_수는_메시지_수가_아니라_방_수이고_떠난_방은_세지_않는다() throws Exception {
		Long first = openedId(open(inquirer, "{\"postId\": " + postId + "}"));
		Long second = openedId(open(inquirer, "{\"companyId\": " + ownerCompanyId + "}"));
		// 안내 메시지만 있는 방은 세지 않는다
		expectUnreadRooms(owner, 0);

		send(inquirer, first, "{\"content\": \"1\"}");
		send(inquirer, first, "{\"content\": \"2\"}");
		expectUnreadRooms(owner, 1);
		send(inquirer, second, "{\"content\": \"3\"}");
		expectUnreadRooms(owner, 2);
		// 내가 보낸 메시지와 남의 방은 세지 않는다
		expectUnreadRooms(inquirer, 0);
		expectUnreadRooms(stranger, 0);

		messages(owner, first, null);
		expectUnreadRooms(owner, 1);

		ChatParticipant left = chatParticipantRepository
			.findByChatRoomIdAndMemberIdAndLeftAtIsNull(second, owner).orElseThrow();
		left.leave(LocalDateTime.now());
		chatParticipantRepository.save(left);
		expectUnreadRooms(owner, 0);

		mockMvc.perform(get("/api/v1/chat-rooms/unread-count")).andExpect(status().isUnauthorized());
	}

	@Test
	void 내_정보_공개를_켜면_상대에게_내_연락처가_보이고_보낸_값만_바뀐다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));
		rooms(inquirer)
			.andExpect(jsonPath("$.data.content[0].opponent.isInfoPublic").value(false))
			.andExpect(jsonPath("$.data.content[0].opponent.phone").value(nullValue()));

		mockMvc.perform(patch("/api/v1/chat-rooms/{id}/settings", roomId)
				.header(HttpHeaders.AUTHORIZATION, bearer(owner))
				.contentType(MediaType.APPLICATION_JSON).content("{\"isInfoPublic\": true}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.isInfoPublic").value(true))
			.andExpect(jsonPath("$.data.notificationEnabled").value(true));

		rooms(inquirer)
			.andExpect(jsonPath("$.data.content[0].opponent.phone").value("010-9700-0001"))
			.andExpect(jsonPath("$.data.content[0].opponent.email").value("chat-owner@test.com"));
		mockMvc.perform(get("/api/v1/chat-rooms/{id}", roomId).header(HttpHeaders.AUTHORIZATION, bearer(inquirer)))
			.andExpect(jsonPath("$.data.settings.isInfoPublic").value(false))
			.andExpect(jsonPath("$.data.room.opponent.isInfoPublic").value(true));
	}

	// ---------- 신고 대상 확인 (14-1, 대철용) ----------

	@Test
	void 신고_대상은_참여자만_확인할_수_있고_상대가_신고당하는_회원이다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));

		ChatRoomReference target = chatModerationService.getReportTarget(roomId, inquirer);
		assertThat(target.reportedMemberId()).isEqualTo(owner);
		assertThat(target.postId()).isEqualTo(postId);
		assertThatThrownBy(() -> chatModerationService.getReportTarget(roomId, stranger))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(ErrorCode.CHAT_ROOM_NOT_FOUND);
	}

	// ---------- 차단·나가기 (12-2) ----------

	@Test
	void 차단하면_양쪽_다_보낼_수_없고_상대는_차단당한_것을_모르며_해제하면_다시_보낸다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));
		send(owner, roomId, "{\"content\": \"차단 전\"}").andExpect(status().isCreated());

		block(inquirer, roomId).andExpect(status().isOk());
		block(inquirer, roomId).andExpect(status().isOk());

		send(inquirer, roomId, "{\"content\": \"나\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CHAT_OPPONENT_BLOCKED"));
		send(owner, roomId, "{\"content\": \"상대\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CHAT_SEND_NOT_ALLOWED"))
			.andExpect(jsonPath("$.error.message").value("메시지를 보낼 수 없습니다."));
		rooms(inquirer).andExpect(jsonPath("$.data.content[0].blocked").value(true));
		room(inquirer, roomId).andExpect(jsonPath("$.data.room.blocked").value(true));
		// 상대 쪽에는 차단 표시가 없다
		rooms(owner).andExpect(jsonPath("$.data.content[0].blocked").value(false));
		room(owner, roomId).andExpect(jsonPath("$.data.room.blocked").value(false));
		// 지난 대화는 그대로 보인다
		messages(inquirer, roomId, null).andExpect(jsonPath("$.data.messages[1].content").value("차단 전"));

		// 상대가 해제를 불러도 내 차단은 풀리지 않는다
		unblock(owner, roomId).andExpect(status().isOk());
		send(owner, roomId, "{\"content\": \"상대\"}").andExpect(status().isConflict());

		unblock(inquirer, roomId).andExpect(status().isOk());
		rooms(inquirer).andExpect(jsonPath("$.data.content[0].blocked").value(false));
		send(inquirer, roomId, "{\"content\": \"나\"}").andExpect(status().isCreated());
		send(owner, roomId, "{\"content\": \"상대\"}").andExpect(status().isCreated());
	}

	@Test
	void 차단은_그_방에만_걸린다() throws Exception {
		Long blocked = openedId(open(inquirer, "{\"postId\": " + postId + "}"));
		Long another = openedId(open(inquirer, "{\"companyId\": " + ownerCompanyId + "}"));
		block(owner, blocked).andExpect(status().isOk());

		send(inquirer, blocked, "{\"content\": \"1\"}").andExpect(status().isConflict());
		send(inquirer, another, "{\"content\": \"2\"}").andExpect(status().isCreated());
	}

	@Test
	void 나가면_내_목록에서_빠지고_상대는_대화를_보지만_더_보낼_수_없다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));
		send(owner, roomId, "{\"content\": \"안 읽은 메시지\"}");
		mockMvc.perform(patch("/api/v1/chat-rooms/{id}/settings", roomId)
			.header(HttpHeaders.AUTHORIZATION, bearer(inquirer))
			.contentType(MediaType.APPLICATION_JSON).content("{\"isInfoPublic\": true}"));
		expectUnreadRooms(inquirer, 1);

		leave(inquirer, roomId).andExpect(status().isOk());

		rooms(inquirer).andExpect(jsonPath("$.data.totalElements").value(0));
		expectUnreadRooms(inquirer, 0);
		messages(inquirer, roomId, null).andExpect(status().isNotFound());
		send(inquirer, roomId, "{\"content\": \"나\"}").andExpect(status().isNotFound());
		leave(inquirer, roomId).andExpect(status().isNotFound());

		rooms(owner)
			.andExpect(jsonPath("$.data.content[0].opponent.left").value(true))
			.andExpect(jsonPath("$.data.content[0].opponent.withdrawn").value(false))
			.andExpect(jsonPath("$.data.content[0].opponent.name").value("김문의"))
			.andExpect(jsonPath("$.data.content[0].opponent.phone").value(nullValue()))
			.andExpect(jsonPath("$.data.content[0].lastMessagePreview").value("참여자가 대화방을 나갔습니다."));
		messages(owner, roomId, null).andExpect(jsonPath("$.data.messages.length()").value(3));
		send(owner, roomId, "{\"content\": \"계세요?\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CHAT_OPPONENT_LEFT"));
		// 나간 뒤에도 신고 대상은 찾을 수 있다
		assertThat(chatModerationService.getReportTarget(roomId, inquirer).reportedMemberId()).isEqualTo(owner);
	}

	@Test
	void 나갔다가_채팅하기를_다시_누르면_예전_대화가_보이고_다시_주고받는다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));
		send(inquirer, roomId, "{\"content\": \"예전 대화\"}");
		leave(inquirer, roomId);

		open(inquirer, "{\"postId\": " + postId + "}")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.chatRoomId").value(roomId))
			.andExpect(jsonPath("$.data.created").value(false));
		// 이미 들어와 있으면 안내가 더 생기지 않는다
		open(inquirer, "{\"postId\": " + postId + "}");

		messages(inquirer, roomId, null).andExpect(jsonPath("$.data.messages[*].content").value(contains(
			"대화가 시작되었습니다.", "예전 대화", "참여자가 대화방을 나갔습니다.", "대화가 다시 시작되었습니다.")));
		rooms(owner).andExpect(jsonPath("$.data.content[0].opponent.left").value(false));
		send(owner, roomId, "{\"content\": \"다시 안녕하세요\"}").andExpect(status().isCreated());
	}

	@Test
	void 탈퇴한_회원은_남은_토큰으로_나갔던_방에_다시_들어갈_수_없다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));
		leave(inquirer, roomId);
		Member member = memberRepository.findById(inquirer).orElseThrow();
		member.withdraw(LocalDateTime.now());
		memberRepository.save(member);

		open(inquirer, "{\"postId\": " + postId + "}").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("MEMBER_WITHDRAWN"));
	}

	@Test
	void 참여하지_않은_방은_차단하거나_나갈_수_없다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));

		block(stranger, roomId).andExpect(status().isNotFound());
		unblock(stranger, roomId).andExpect(status().isNotFound());
		leave(stranger, roomId).andExpect(status().isNotFound());
		mockMvc.perform(post("/api/v1/chat-rooms/{id}/leave", roomId)).andExpect(status().isUnauthorized());
	}

	@Test
	void 메시지_보내기가_기다리는_사이_상대가_차단하면_그_메시지는_들어가지_않는다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));

		CompletableFuture<Integer> sending = new TransactionTemplate(transactionManager).execute(tx -> {
			chatRoomRepository.findForUpdate(roomId).orElseThrow();
			CompletableFuture<Integer> request = CompletableFuture.supplyAsync(() -> {
				try {
					return send(inquirer, roomId, "{\"content\": \"끼어든 메시지\"}").andReturn().getResponse()
						.getStatus();
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			});
			awaitLockWait();
			chatRoomService.block(owner, roomId);
			return request;
		});

		assertThat(sending.get(30, TimeUnit.SECONDS)).isEqualTo(409);
		messages(owner, roomId, null).andExpect(jsonPath("$.data.messages.length()").value(1));
	}

	@Test
	void 정보_공개_설정이_기다리는_사이_나가면_공개가_다시_켜지지_않는다() throws Exception {
		Long roomId = openedId(open(inquirer, "{\"postId\": " + postId + "}"));

		CompletableFuture<Integer> changing = new TransactionTemplate(transactionManager).execute(tx -> {
			chatRoomRepository.findForUpdate(roomId).orElseThrow();
			CompletableFuture<Integer> request = CompletableFuture.supplyAsync(() -> {
				try {
					return mockMvc.perform(patch("/api/v1/chat-rooms/{id}/settings", roomId)
						.header(HttpHeaders.AUTHORIZATION, bearer(inquirer)).contentType(MediaType.APPLICATION_JSON)
						.content("{\"isInfoPublic\": true}")).andReturn().getResponse().getStatus();
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			});
			awaitLockWait();
			chatRoomService.leave(inquirer, roomId);
			return request;
		});

		assertThat(changing.get(30, TimeUnit.SECONDS)).isEqualTo(404);
		room(owner, roomId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.room.opponent.left").value(true))
			.andExpect(jsonPath("$.data.room.opponent.isInfoPublic").value(false))
			.andExpect(jsonPath("$.data.room.opponent.phone").value(nullValue()))
			.andExpect(jsonPath("$.data.room.opponent.email").value(nullValue()));
	}

	// ---------- 도우미 ----------

	private ResultActions block(long memberId, long roomId) throws Exception {
		return mockMvc.perform(put("/api/v1/chat-rooms/{id}/block", roomId)
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId)));
	}

	private ResultActions unblock(long memberId, long roomId) throws Exception {
		return mockMvc.perform(delete("/api/v1/chat-rooms/{id}/block", roomId)
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId)));
	}

	private ResultActions leave(long memberId, long roomId) throws Exception {
		return mockMvc.perform(post("/api/v1/chat-rooms/{id}/leave", roomId)
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId)));
	}

	private ResultActions room(long memberId, long roomId) throws Exception {
		return mockMvc.perform(get("/api/v1/chat-rooms/{id}", roomId)
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId)));
	}

	/** 다른 요청이 방 잠금을 기다리기 시작할 때까지 기다린다. 기다리는 동안 그 연결의 FOR UPDATE 쿼리가 실행 중으로 보인다 */
	private void awaitLockWait() {
		long deadline = System.currentTimeMillis() + 10_000;
		while (jdbcTemplate.queryForObject("SELECT COUNT(*) FROM information_schema.PROCESSLIST "
			+ "WHERE ID <> CONNECTION_ID() AND INFO LIKE '%for update%'", Integer.class) == 0) {
			if (System.currentTimeMillis() > deadline) {
				throw new IllegalStateException("10초 안에 잠금 대기가 생기지 않았습니다");
			}
			try {
				Thread.sleep(20);
			} catch (InterruptedException e) {
				throw new IllegalStateException(e);
			}
		}
	}

	private ResultActions open(long memberId, String body) throws Exception {
		return mockMvc.perform(post("/api/v1/chat-rooms").header(HttpHeaders.AUTHORIZATION, bearer(memberId))
			.contentType(MediaType.APPLICATION_JSON).content(body));
	}

	/** 이 종류의 글을 올리고 문의자가 채팅을 시작한다 */
	private Long openRoomOf(PostType postType) throws Exception {
		Long id = postRepository.save(Post.builder()
			.memberId(owner).companyId(ownerCompanyId).postType(postType)
			.title(postType.name()).content("내용").isContactPublic(true).build()).getPostId();
		return openedId(open(inquirer, "{\"postId\": " + id + "}"));
	}

	private ResultActions roomsOf(String service, String param, String value) throws Exception {
		return mockMvc.perform(get("/api/v1/chat-rooms").param("service", service).param(param, value)
			.header(HttpHeaders.AUTHORIZATION, bearer(inquirer)));
	}

	private void expectRooms(String service, Long... roomIds) throws Exception {
		roomsOf(service, "page", "1")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content[*].chatRoomId")
				.value(contains(Arrays.stream(roomIds).map(Long::intValue).toArray())))
			.andExpect(jsonPath("$.data.totalElements").value(roomIds.length));
	}

	private void expectUnreadRooms(long memberId, int count) throws Exception {
		mockMvc.perform(get("/api/v1/chat-rooms/unread-count").header(HttpHeaders.AUTHORIZATION, bearer(memberId)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.unreadRoomCount").value(count));
	}

	private Long openedId(ResultActions result) throws Exception {
		Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.data.chatRoomId");
		return id.longValue();
	}

	private ResultActions send(long memberId, long roomId, String body) throws Exception {
		return mockMvc.perform(post("/api/v1/chat-rooms/{id}/messages", roomId)
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId))
			.contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private Long sentId(ResultActions result) throws Exception {
		Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.data.chatMessageId");
		return id.longValue();
	}

	private ResultActions messages(long memberId, long roomId, Long after) throws Exception {
		var request = get("/api/v1/chat-rooms/{id}/messages", roomId).header(HttpHeaders.AUTHORIZATION, bearer(memberId));
		if (after != null) {
			request.param("after", String.valueOf(after));
		}
		return mockMvc.perform(request);
	}

	private ResultActions rooms(long memberId) throws Exception {
		return mockMvc.perform(get("/api/v1/chat-rooms").header(HttpHeaders.AUTHORIZATION, bearer(memberId)))
			.andExpect(status().isOk());
	}

	private String bearer(long memberId) {
		return "Bearer " + jwtProvider.createAccessToken(memberId, "USER");
	}

	private Long saveMember(String email, String phone, String name, MemberType memberType) {
		return memberRepository.save(Member.signUp(email, "{noop}password", name, phone, memberType)).getMemberId();
	}

	private Long saveCompany(Long memberId) {
		return companyRepository.save(Company.builder()
			.memberId(memberId)
			.name("예시포장")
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

	private Long savePost(Long writerId, String title) {
		return postRepository.save(Post.builder()
			.memberId(writerId).companyId(ownerCompanyId).postType(PostType.REQUEST)
			.title(title).content("내용").isContactPublic(true).build()).getPostId();
	}

	private Long saveFile(Long uploaderId, String folder, String originalName) {
		String extension = originalName.substring(originalName.lastIndexOf('.') + 1);
		String contentType = extension.equals("pdf") ? "application/pdf" : "image/" + extension;
		return fileRepository.save(File.register(uploaderId, originalName,
			folder + "/" + uploaderId + "/" + UUID.randomUUID() + "." + extension, contentType, 1024)).getFileId();
	}
}
