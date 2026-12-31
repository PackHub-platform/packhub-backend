package com.example.packhub.domain.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.admin.entity.MemberAdminMemo;
import com.example.packhub.domain.admin.repository.MemberAdminMemoRepository;
import com.example.packhub.domain.chat.dto.ChatRoomReference;
import com.example.packhub.domain.chat.repository.ChatMessageRepository;
import com.example.packhub.domain.chat.repository.ChatParticipantRepository;
import com.example.packhub.domain.chat.repository.ChatRoomRepository;
import com.example.packhub.domain.chat.service.ChatModerationService;
import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.company.repository.CompanyRepository;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberStatus;
import com.example.packhub.domain.member.entity.MemberStatusHistory;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberProfileRepository;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.member.repository.MemberStatusHistoryRepository;
import com.example.packhub.domain.member.repository.RefreshTokenRepository;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostType;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.domain.subscription.entity.BillingCycle;
import com.example.packhub.domain.subscription.entity.Payment;
import com.example.packhub.domain.subscription.entity.Subscription;
import com.example.packhub.domain.subscription.entity.SubscriptionStatus;
import com.example.packhub.domain.subscription.repository.PaymentRepository;
import com.example.packhub.domain.subscription.repository.PlanRepository;
import com.example.packhub.domain.subscription.repository.SubscriptionRepository;
import com.example.packhub.global.security.jwt.JwtProvider;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import com.example.packhub.domain.member.service.WithdrawalService;

/**
 * 회원 탈퇴 (10-6). 이용권 정리 자체는 대철 쪽 SubscriptionApiTest가 상태별로 확인하고,
 * 여기서는 탈퇴 흐름(회원·글·업체·채팅·로그인)과 "결제 확인 중이면 아무것도 안 바뀐다"를 확인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class WithdrawalApiTest {

	private static final String EMAIL = "leave@test.com";
	private static final String PHONE = "01097500001";
	private static final String PASSWORD = "leavePass1!";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private MemberProfileRepository memberProfileRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private CompanyRepository companyRepository;

	@Autowired
	private PostRepository postRepository;

	@Autowired
	private ChatRoomRepository chatRoomRepository;

	@Autowired
	private ChatParticipantRepository chatParticipantRepository;

	@Autowired
	private ChatMessageRepository chatMessageRepository;

	@Autowired
	private PaymentRepository paymentRepository;

	@Autowired
	private ChatModerationService chatModerationService;

	@Autowired
	private PlanRepository planRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private MemberAdminMemoRepository memberAdminMemoRepository;

	@Autowired
	private MemberStatusHistoryRepository memberStatusHistoryRepository;

	@Autowired
	private SubscriptionRepository subscriptionRepository;

	@Autowired
	private JwtProvider jwtProvider;

	@Autowired
	private WithdrawalService withdrawalService;

	@Autowired
	private PlatformTransactionManager transactionManager;

	/** 탈퇴하는 기업회원 (업체·글이 있다) */
	private Long leaver;
	private Long companyId;
	private Long postId;
	/** 탈퇴하는 회원과 채팅하던 일반회원 */
	private Long other;
	private Long otherPostId;

	@BeforeEach
	void setUp() {
		leaver = memberRepository.save(Member.signUp(EMAIL, passwordEncoder.encode(PASSWORD), "김탈퇴", PHONE,
			MemberType.COMPANY)).getMemberId();
		other = memberRepository.save(Member.signUp("stay@test.com", passwordEncoder.encode(PASSWORD), "박남음",
			"01097500002", MemberType.GENERAL)).getMemberId();
		companyId = companyRepository.save(Company.builder()
			.memberId(leaver).name("탈퇴포장").industry("연포장").products("파우치").businessHours("09:00 - 18:00")
			.contactPhone("02-1234-5678").address("경기 파주시 1").representativeName("홍길동")
			.foundedDate(LocalDate.of(2015, 3, 2)).employeeCount(12).description("설명").build()).getCompanyId();
		postId = savePost(leaver, "탈퇴 회원의 의뢰");
		otherPostId = savePost(other, "남은 회원의 중고");
	}

	@AfterEach
	void cleanUp() {
		memberAdminMemoRepository.deleteAllInBatch();
		memberStatusHistoryRepository.deleteAllInBatch();
		subscriptionRepository.deleteAllInBatch();
		chatMessageRepository.deleteAllInBatch();
		chatParticipantRepository.deleteAllInBatch();
		chatRoomRepository.deleteAllInBatch();
		paymentRepository.deleteAllInBatch();
		postRepository.deleteAllInBatch();
		companyRepository.deleteAllInBatch();
		memberProfileRepository.deleteAllInBatch();
		refreshTokenRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	@Test
	void 탈퇴하면_정보가_가려지고_업체와_글이_지워지고_로그인할_수_없다() throws Exception {
		String login = login(EMAIL).andReturn().getResponse().getContentAsString();
		String access = JsonPath.read(login, "$.data.accessToken");
		String refresh = JsonPath.read(login, "$.data.refreshToken");
		jdbcTemplate.update("INSERT INTO MemberProfile (memberId, nickname) VALUES (?, '닉네임')", leaver);

		withdraw(access, PASSWORD).andExpect(status().isOk());

		Member member = memberRepository.findById(leaver).orElseThrow();
		assertThat(member.getStatus()).isEqualTo(MemberStatus.WITHDRAWN);
		assertThat(member.getWithdrawnAt()).isNotNull();
		assertThat(member.getName()).isEqualTo("탈퇴한 회원");
		assertThat(member.getEmail()).isNotEqualTo(EMAIL);
		assertThat(member.getPhone()).isNotEqualTo(PHONE);
		// 같은 이메일·번호로 다시 가입할 수 있다
		assertThat(memberRepository.existsByEmail(EMAIL)).isFalse();
		assertThat(memberRepository.existsByPhone(PHONE)).isFalse();
		assertThat(memberProfileRepository.findById(leaver)).isEmpty();

		assertThat(companyRepository.findById(companyId).orElseThrow().isDeleted()).isTrue();
		assertThat(postRepository.findById(postId).orElseThrow().getDeletedAt()).isNotNull();
		assertThat(postRepository.findById(otherPostId).orElseThrow().getDeletedAt()).isNull();

		login(EMAIL).andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/v1/auth/reissue").contentType(MediaType.APPLICATION_JSON)
				.content("{\"refreshToken\": \"" + refresh + "\"}"))
			.andExpect(status().isUnauthorized());
		// 남은 Access Token으로 다시 탈퇴를 불러도 막힌다
		withdraw(access, PASSWORD).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("MEMBER_WITHDRAWN"));
	}

	@Test
	void 채팅방은_상대에게_남고_탈퇴한_회원으로_보이며_더_보낼_수_없다() throws Exception {
		String otherAccess = accessToken("stay@test.com");
		Number roomId = JsonPath.read(mockMvc.perform(post("/api/v1/chat-rooms")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + otherAccess).contentType(MediaType.APPLICATION_JSON)
				.content("{\"postId\": " + postId + "}"))
			.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.data.chatRoomId");
		String leaverAccess = accessToken(EMAIL);

		withdraw(leaverAccess, PASSWORD).andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/chat-rooms").header(HttpHeaders.AUTHORIZATION, "Bearer " + otherAccess))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content[0].chatRoomId").value(roomId.intValue()))
			.andExpect(jsonPath("$.data.content[0].opponent.name").value("탈퇴한 회원"))
			.andExpect(jsonPath("$.data.content[0].opponent.withdrawn").value(true))
			.andExpect(jsonPath("$.data.content[0].opponent.left").value(true))
			.andExpect(jsonPath("$.data.content[0].opponent.phone").doesNotExist())
			.andExpect(jsonPath("$.data.content[0].lastMessagePreview").value("상대방이 탈퇴했습니다."));
		mockMvc.perform(post("/api/v1/chat-rooms/{id}/messages", roomId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + otherAccess).contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\": \"계세요?\"}"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CHAT_OPPONENT_LEFT"));
		// 탈퇴한 회원은 남은 토큰으로도 방에 들어갈 수 없다
		mockMvc.perform(get("/api/v1/chat-rooms/{id}/messages", roomId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + leaverAccess))
			.andExpect(status().isNotFound());
	}

	@Test
	void 채팅방을_신고한_사람이_탈퇴해도_관리자는_그_신고의_상대를_찾을_수_있다() throws Exception {
		String otherAccess = accessToken("stay@test.com");
		Number roomId = JsonPath.read(mockMvc.perform(post("/api/v1/chat-rooms")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + otherAccess).contentType(MediaType.APPLICATION_JSON)
				.content("{\"postId\": " + postId + "}"))
			.andReturn().getResponse().getContentAsString(), "$.data.chatRoomId");
		// 탈퇴하는 쪽(leaver)이 상대(other)를 신고했다고 보고, 신고자가 탈퇴한 뒤에 관리자가 다시 확인한다
		withdraw(accessToken(EMAIL), PASSWORD).andExpect(status().isOk());

		ChatRoomReference target = chatModerationService.getReportTarget(roomId.longValue(), leaver);
		assertThat(target.reportedMemberId()).isEqualTo(other);
	}

	@Test
	void 비밀번호가_틀리면_400이고_아무것도_바뀌지_않는다() throws Exception {
		withdraw(accessToken(EMAIL), "wrongPass1!")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("CURRENT_PASSWORD_MISMATCH"));

		assertThat(memberRepository.findById(leaver).orElseThrow().getStatus()).isEqualTo(MemberStatus.ACTIVE);
		assertThat(postRepository.findById(postId).orElseThrow().getDeletedAt()).isNull();
		login(EMAIL).andExpect(status().isOk());
	}

	@Test
	void 결제_결과를_확인하는_중이면_409이고_업체와_글도_그대로다() throws Exception {
		Payment unconfirmed = Payment.pending("PH-20261219-900001", leaver,
			planRepository.findByIsActiveTrueOrderByPlanIdAsc().get(0), BillingCycle.MONTHLY);
		unconfirmed.markUnconfirmed();
		paymentRepository.save(unconfirmed);

		withdraw(accessToken(EMAIL), PASSWORD)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PAYMENT_RESULT_PENDING"));

		assertThat(memberRepository.findById(leaver).orElseThrow().getStatus()).isEqualTo(MemberStatus.ACTIVE);
		assertThat(companyRepository.findById(companyId).orElseThrow().isDeleted()).isFalse();
		assertThat(postRepository.findById(postId).orElseThrow().getDeletedAt()).isNull();
	}

	@Test
	void 탈퇴하면_관리자_메모도_지운다() throws Exception {
		memberAdminMemoRepository.save(MemberAdminMemo.write(leaver, "연락처 010-0000-0000으로 안내함", other));
		memberAdminMemoRepository.save(MemberAdminMemo.write(other, "남은 회원 메모", other));

		withdraw(accessToken(EMAIL), PASSWORD).andExpect(status().isOk());

		assertThat(memberAdminMemoRepository.findByMemberId(leaver)).isEmpty();
		assertThat(memberAdminMemoRepository.findByMemberId(other)).isPresent();
	}

	@Test
	void 관리자가_계정을_삭제하면_탈퇴와_같이_정리되고_사유가_이력에_남는다() throws Exception {
		String refresh = JsonPath.read(login(EMAIL).andReturn().getResponse().getContentAsString(),
			"$.data.refreshToken");
		Long admin = memberRepository.save(Member.signUp("admin@test.com", "encoded", "관리자", "01097500009",
			MemberType.GENERAL)).getMemberId();
		jdbcTemplate.update("UPDATE Member SET role = 'ADMIN' WHERE memberId = ?", admin);
		Long subscriptionId = subscriptionRepository.save(Subscription.startPaid(leaver,
			planRepository.findByIsActiveTrueOrderByPlanIdAsc().get(0).getPlanId(), BillingCycle.MONTHLY,
			LocalDate.now(), null)).getSubscriptionId();
		memberAdminMemoRepository.save(MemberAdminMemo.write(leaver, "메모", admin));

		mockMvc.perform(put("/api/v1/admin/members/" + leaver + "/account")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(admin, "ADMIN"))
				.contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"WITHDRAWN\", \"reason\": \"사기 신고 확인\"}"))
			.andExpect(status().isOk());

		Member member = memberRepository.findById(leaver).orElseThrow();
		assertThat(member.getStatus()).isEqualTo(MemberStatus.WITHDRAWN);
		assertThat(member.getName()).isEqualTo("탈퇴한 회원");
		assertThat(memberRepository.existsByEmail(EMAIL)).isFalse();
		assertThat(companyRepository.findById(companyId).orElseThrow().isDeleted()).isTrue();
		assertThat(postRepository.findById(postId).orElseThrow().getDeletedAt()).isNotNull();
		assertThat(postRepository.findById(otherPostId).orElseThrow().getDeletedAt()).isNull();
		assertThat(subscriptionRepository.findById(subscriptionId).orElseThrow().getStatus())
			.isEqualTo(SubscriptionStatus.EXPIRED);
		assertThat(memberAdminMemoRepository.findByMemberId(leaver)).isEmpty();
		MemberStatusHistory history =
			memberStatusHistoryRepository.findByMemberIdOrderByMemberStatusHistoryIdDesc(leaver).get(0);
		assertThat(history.getFromStatus()).isEqualTo(MemberStatus.ACTIVE);
		assertThat(history.getToStatus()).isEqualTo(MemberStatus.WITHDRAWN);
		assertThat(history.getReason()).isEqualTo("사기 신고 확인");
		assertThat(history.getChangedBy()).isEqualTo(admin);

		login(EMAIL).andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/v1/auth/reissue").contentType(MediaType.APPLICATION_JSON)
				.content("{\"refreshToken\": \"" + refresh + "\"}"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void 관리자가_삭제하는_중에_회원이_탈퇴하면_기다렸다가_403으로_막힌다() throws Exception {
		String access = accessToken(EMAIL);
		TransactionTemplate adminTx = new TransactionTemplate(transactionManager);
		adminTx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);

		CompletableFuture<Integer> selfWithdrawal = adminTx.execute(tx -> {
			// 관리자 삭제가 회원 행을 잠근 채로, 회원의 탈퇴 요청이 들어온다
			memberRepository.findForUpdateByMemberId(leaver).orElseThrow();
			CompletableFuture<Integer> request = CompletableFuture.supplyAsync(() -> {
				try {
					return withdraw(access, PASSWORD).andReturn().getResponse().getStatus();
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			});
			awaitLockWait();
			withdrawalService.withdrawByAdmin(leaver, other, "관리자 삭제");
			return request;
		});

		assertThat(selfWithdrawal.get(30, TimeUnit.SECONDS)).isEqualTo(403);
		assertThat(memberStatusHistoryRepository.findByMemberIdOrderByMemberStatusHistoryIdDesc(leaver)).hasSize(1);
	}

	@Test
	void 로그인하지_않으면_401이다() throws Exception {
		mockMvc.perform(post("/api/v1/members/me/withdraw").contentType(MediaType.APPLICATION_JSON)
				.content("{\"password\": \"" + PASSWORD + "\"}"))
			.andExpect(status().isUnauthorized());
	}

	/** 다른 요청이 행 잠금을 기다리기 시작할 때까지 기다린다 (시간을 정해 두고 기다리면, 요청이 늦게 오면 잠금 없이도 통과할 수 있다) */
	private void awaitLockWait() {
		long deadline = System.currentTimeMillis() + 10_000;
		// 잠금을 기다리는 동안에는 그 연결의 FOR UPDATE 쿼리가 실행 중으로 보인다 (같은 DB 계정의 연결만 보임)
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

	private ResultActions withdraw(String access, String password) throws Exception {
		return mockMvc.perform(post("/api/v1/members/me/withdraw").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON).content("{\"password\": \"" + password + "\"}"));
	}

	private String accessToken(String email) throws Exception {
		return JsonPath.read(login(email).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(),
			"$.data.accessToken");
	}

	private ResultActions login(String email) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\": \"" + email + "\", \"password\": \"" + PASSWORD + "\"}"));
	}

	private Long savePost(Long writerId, String title) {
		return postRepository.save(Post.builder().memberId(writerId).postType(PostType.REQUEST)
			.title(title).content("내용").isContactPublic(true).build()).getPostId();
	}
}
