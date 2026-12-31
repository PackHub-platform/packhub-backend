package com.example.packhub.domain.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.chat.dto.ChatMessageListResponse;
import com.example.packhub.domain.chat.dto.ChatMessageResponse;
import com.example.packhub.domain.chat.dto.ChatMessageSendRequest;
import com.example.packhub.domain.chat.dto.ChatRoomOpenRequest;
import com.example.packhub.domain.chat.repository.ChatMessageRepository;
import com.example.packhub.domain.chat.repository.ChatParticipantRepository;
import com.example.packhub.domain.chat.repository.ChatRoomRepository;
import com.example.packhub.domain.chat.service.ChatMessageService;
import com.example.packhub.domain.chat.service.ChatRoomService;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.member.repository.MemberStatusHistoryRepository;
import com.example.packhub.domain.member.service.WithdrawalService;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostType;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.global.security.jwt.JwtProperties;
import com.example.packhub.global.security.jwt.JwtProvider;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/**
 * 채팅 실시간 받기 (12-4). 서버를 실제 포트에 띄우고 웹소켓으로 연결해, 프론트가 받는 STOMP 내용을 그대로 확인한다.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ChatWebSocketTest {

	private static final String CHAT = "/user/queue/chat";
	private static final String PROBE = "구독 확인";
	private static final String FRONT_ORIGIN = "http://localhost:3000";

	@LocalServerPort
	private int port;

	@Autowired
	private ChatRoomService chatRoomService;

	@Autowired
	private ChatMessageService chatMessageService;

	@Autowired
	private WithdrawalService withdrawalService;

	@Autowired
	private ChatRoomRepository chatRoomRepository;

	@Autowired
	private ChatParticipantRepository chatParticipantRepository;

	@Autowired
	private ChatMessageRepository chatMessageRepository;

	@Autowired
	private PostRepository postRepository;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private MemberStatusHistoryRepository memberStatusHistoryRepository;

	@Autowired
	private JwtProvider jwtProvider;

	@Autowired
	private JwtProperties jwtProperties;

	@Autowired
	private SimpMessagingTemplate messagingTemplate;

	@Autowired
	private PlatformTransactionManager transactionManager;

	@Autowired
	@Qualifier("taskScheduler")
	private ThreadPoolTaskScheduler taskScheduler;

	private final List<Client> clients = new ArrayList<>();
	private Long owner;
	private Long inquirer;
	private Long stranger;
	private Long roomId;

	@BeforeEach
	void setUp() {
		owner = saveMember("ws-owner@test.com", "010-9800-0001", "최유성");
		inquirer = saveMember("ws-inquirer@test.com", "010-9800-0002", "김문의");
		stranger = saveMember("ws-stranger@test.com", "010-9800-0003", "박남");
		Long postId = postRepository.save(Post.builder().memberId(owner).postType(PostType.REQUEST)
			.title("지퍼파우치 제작").content("내용").isContactPublic(true).build()).getPostId();
		roomId = chatRoomService.open(inquirer, new ChatRoomOpenRequest(postId, null)).chatRoomId();
	}

	@AfterEach
	void cleanUp() throws Exception {
		for (Client client : clients) {
			client.session.close();
		}
		chatMessageRepository.deleteAllInBatch();
		chatParticipantRepository.deleteAllInBatch();
		chatRoomRepository.deleteAllInBatch();
		postRepository.deleteAllInBatch();
		memberStatusHistoryRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	// ---------- 받기 ----------

	@Test
	void 메시지를_보내면_상대와_나의_모든_연결이_바로_받고_다른_회원은_받지_않는다() throws Exception {
		Client ownerTab = subscribe(owner);
		Client ownerPhone = subscribe(owner);
		Client sender = subscribe(inquirer);
		Client other = subscribe(stranger);

		ChatMessageResponse sent = send(inquirer, "견적 얼마예요?");

		for (Client client : List.of(ownerTab, ownerPhone, sender)) {
			String event = client.nextEvent();
			assertThat(JsonPath.<String>read(event, "$.type")).isEqualTo("MESSAGE");
			assertThat(JsonPath.<Integer>read(event, "$.chatRoomId")).isEqualTo(roomId.intValue());
			assertThat(JsonPath.<Integer>read(event, "$.message.chatMessageId"))
				.isEqualTo(sent.chatMessageId().intValue());
			assertThat(JsonPath.<String>read(event, "$.message.content")).isEqualTo("견적 얼마예요?");
			assertThat(JsonPath.<Boolean>read(event, "$.message.mine")).isEqualTo(client == sender);
			// REST 응답과 같은 글자 모양의 시각이다 (숫자 배열이 아님)
			assertThat(JsonPath.<String>read(event, "$.message.createdAt")).startsWith("20").contains("T");
		}
		other.expectNoEvent();
	}

	@Test
	void 상대가_메시지를_읽으면_읽은_번호를_한_번만_받는다() throws Exception {
		Client sender = subscribe(inquirer);
		Long messageId = send(inquirer, "확인 부탁드립니다").chatMessageId();
		sender.nextEvent();

		chatMessageService.getMessages(owner, roomId, null, null, 50);

		String event = sender.nextEvent();
		assertThat(JsonPath.<String>read(event, "$.type")).isEqualTo("READ");
		assertThat(JsonPath.<Integer>read(event, "$.chatRoomId")).isEqualTo(roomId.intValue());
		assertThat(JsonPath.<Integer>read(event, "$.opponentLastReadMessageId")).isEqualTo(messageId.intValue());

		chatMessageService.getMessages(owner, roomId, null, null, 50);
		sender.expectNoEvent();
	}

	@Test
	void 저장이_취소된_메시지는_보내지_않는다() throws Exception {
		Client client = subscribe(owner);

		new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
			send(inquirer, "취소될 메시지");
			tx.setRollbackOnly();
		});

		client.expectNoEvent();
		send(inquirer, "저장된 메시지");
		assertThat(JsonPath.<String>read(client.nextEvent(), "$.message.content")).isEqualTo("저장된 메시지");
	}

	@Test
	void 나가면_상대만_안내를_받고_나간_회원은_더_받지_않는다() throws Exception {
		Client leaver = subscribe(inquirer);
		Client remaining = subscribe(owner);

		chatRoomService.leave(inquirer, roomId);

		String event = remaining.nextEvent();
		assertThat(JsonPath.<String>read(event, "$.message.messageType")).isEqualTo("SYSTEM");
		assertThat(JsonPath.<String>read(event, "$.message.content")).isEqualTo("참여자가 대화방을 나갔습니다.");
		leaver.expectNoEvent();
	}

	@Test
	void 상대가_탈퇴하면_안내를_받는다() throws Exception {
		Client remaining = subscribe(owner);

		withdrawalService.withdrawByAdmin(inquirer, owner, "탈퇴 처리");

		assertThat(JsonPath.<String>read(remaining.nextEvent(), "$.message.content")).isEqualTo("상대방이 탈퇴했습니다.");
	}

	@Test
	void 끊긴_사이에_온_메시지는_다시_연결한_뒤_after로_받는다() throws Exception {
		Client before = subscribe(owner);
		Long last = chatMessageService.getMessages(owner, roomId, null, null, 50).messages().get(0).chatMessageId();
		before.session.close();
		before.closed.get(5, TimeUnit.SECONDS);

		send(inquirer, "놓친 메시지 1");
		send(inquirer, "놓친 메시지 2");

		subscribe(owner).expectNoEvent();
		ChatMessageListResponse missed = chatMessageService.getMessages(owner, roomId, last, null, 50);
		assertThat(missed.messages()).extracting(ChatMessageResponse::content)
			.containsExactly("놓친 메시지 1", "놓친 메시지 2");
	}

	// ---------- 연결 권한 ----------

	@Test
	void 토큰이_없거나_틀리거나_만료됐으면_에러_코드를_받고_끊긴다() throws Exception {
		expectConnectError(null, "UNAUTHORIZED");
		expectConnectError("Bearer wrong", "UNAUTHORIZED");
		expectConnectError(bearer(owner, Duration.ofSeconds(-1)), "TOKEN_EXPIRED");
	}

	@Test
	void 내_채팅_알림이_아닌_주소는_구독할_수_없고_웹소켓으로는_보낼_수_없다() throws Exception {
		for (String destination : List.of("/queue/chat", "/user/" + owner + "/queue/chat", "/queue/**")) {
			Client client = connect(inquirer);
			client.sendFrame("SUBSCRIBE\nid:0\ndestination:" + destination + "\n\n");
			client.expectError("FORBIDDEN");
		}

		Client victim = subscribe(owner);
		Client attacker = connect(inquirer);
		attacker.sendFrame("SEND\ndestination:/user/" + owner + "/queue/chat\n\n{\"type\":\"MESSAGE\"}");
		attacker.expectError("FORBIDDEN");
		victim.expectNoEvent();
	}

	/** CONNECT 전에 온 명령은 Spring이 먼저 막는다. 우리 에러 코드는 아니지만 구독되지 않고 끊긴다 */
	@Test
	void 연결하지_않고_구독하면_거절한다() throws Exception {
		Client client = open(FRONT_ORIGIN);
		client.sendFrame("SUBSCRIBE\nid:0\ndestination:" + CHAT + "\n\n");
		client.expectError("INTERNAL_SERVER_ERROR");
	}

	@Test
	void 토큰이_만료되는_시각에_4001로_끊긴다() throws Exception {
		Client client = open(FRONT_ORIGIN);
		client.connectWith(bearer(owner, Duration.ofSeconds(3)));
		assertThat(client.next()).startsWith("CONNECTED");
		assertThat(client.closed).isNotDone();

		assertThat(client.closed.get(10, TimeUnit.SECONDS).getCode()).isEqualTo(4001);
	}

	@Test
	void 허용하지_않은_사이트에서는_연결할_수_없다() {
		assertThatThrownBy(() -> open("https://evil.example.com")).hasStackTraceContaining("403");
	}

	/** 웹소켓을 켜도 결제 작업은 지금처럼 스레드 하나짜리 스케줄러에서 돈다 (SchedulingConfig) */
	@Test
	void 결제_스케줄러는_스레드_하나로_돈다() {
		assertThat(taskScheduler.getScheduledThreadPoolExecutor().getCorePoolSize()).isEqualTo(1);
		assertThat(taskScheduler.getScheduledThreadPoolExecutor().getTaskCount()).isGreaterThanOrEqualTo(2);
	}

	// ---------- 도우미 ----------

	private ChatMessageResponse send(Long memberId, String content) {
		return chatMessageService.send(memberId, roomId, new ChatMessageSendRequest(content, null));
	}

	private void expectConnectError(String authorization, String code) throws Exception {
		Client client = open(FRONT_ORIGIN);
		client.connectWith(authorization);
		client.expectError(code);
	}

	private Client open(String origin) throws Exception {
		Client client = new Client();
		WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
		headers.setOrigin(origin);
		client.session = new StandardWebSocketClient()
			.execute(client, headers, URI.create("ws://localhost:" + port + "/api/v1/ws")).get(10, TimeUnit.SECONDS);
		clients.add(client);
		return client;
	}

	private Client connect(Long memberId) throws Exception {
		Client client = open(FRONT_ORIGIN);
		client.connectWith("Bearer " + jwtProvider.createAccessToken(memberId, "USER"));
		assertThat(client.next()).startsWith("CONNECTED");
		return client;
	}

	/** 구독은 서버가 따로 답하지 않는다. 확인용 메시지가 도착할 때까지 보내, 구독이 끝난 뒤에 테스트를 시작한다 */
	private Client subscribe(Long memberId) throws Exception {
		Client client = connect(memberId);
		client.sendFrame("SUBSCRIBE\nid:0\ndestination:" + CHAT + "\n\n");
		for (int i = 0; i < 100 && !client.probed; i++) {
			messagingTemplate.convertAndSendToUser(String.valueOf(memberId), "/queue/chat", PROBE);
			TimeUnit.MILLISECONDS.sleep(50);
		}
		assertThat(client.probed).isTrue();
		return client;
	}

	private String bearer(Long memberId, Duration validity) {
		return "Bearer " + new JwtProvider(new JwtProperties(jwtProperties.secret(), validity, Duration.ofDays(14)))
			.createAccessToken(memberId, "USER");
	}

	private Long saveMember(String email, String phone, String name) {
		return memberRepository.save(Member.signUp(email, "{noop}password", name, phone, MemberType.GENERAL))
			.getMemberId();
	}

	/** STOMP 글자를 그대로 주고받는 웹소켓 클라이언트 */
	private static class Client extends TextWebSocketHandler {

		private final BlockingQueue<String> frames = new LinkedBlockingQueue<>();
		private final CompletableFuture<CloseStatus> closed = new CompletableFuture<>();
		private volatile boolean probed;
		private WebSocketSession session;

		@Override
		protected void handleTextMessage(WebSocketSession session, TextMessage message) {
			if (message.getPayload().contains(PROBE)) {
				probed = true;
			} else if (!message.getPayload().isBlank()) {
				frames.add(message.getPayload());
			}
		}

		@Override
		public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
			closed.complete(status);
		}

		void sendFrame(String frame) throws Exception {
			session.sendMessage(new TextMessage(frame + "\0"));
		}

		void connectWith(String authorization) throws Exception {
			sendFrame("CONNECT\naccept-version:1.2\nhost:localhost\nheart-beat:0,0\n"
				+ (authorization == null ? "" : "Authorization:" + authorization + "\n") + "\n");
		}

		String next() throws Exception {
			String frame = frames.poll(10, TimeUnit.SECONDS);
			assertThat(frame).as("10초 안에 받은 내용").isNotNull();
			return frame;
		}

		/** 받은 알림의 JSON 본문 */
		String nextEvent() throws Exception {
			String frame = next();
			assertThat(frame).startsWith("MESSAGE");
			return frame.substring(frame.indexOf("\n\n") + 2, frame.lastIndexOf('\0'));
		}

		void expectNoEvent() throws Exception {
			assertThat(frames.poll(700, TimeUnit.MILLISECONDS)).isNull();
		}

		void expectError(String code) throws Exception {
			assertThat(next()).startsWith("ERROR").contains("message:" + code + "\n");
			closed.get(10, TimeUnit.SECONDS);
		}
	}
}
