package com.example.packhub.domain.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.admin.entity.MemberAdminMemo;
import com.example.packhub.domain.admin.repository.MemberAdminMemoRepository;
import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.company.repository.CompanyRepository;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberStatus;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.entity.MemberStatusHistory;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.member.repository.MemberStatusHistoryRepository;
import com.example.packhub.domain.subscription.entity.BillingCycle;
import com.example.packhub.domain.subscription.entity.Subscription;
import com.example.packhub.domain.subscription.repository.SubscriptionRepository;
import com.example.packhub.global.security.jwt.JwtProvider;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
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

/** 관리자 회원 관리: 회원 현황·목록 (15-1), 회원 통합 관리 팝업의 계정 관리 (15-2·15-3) */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AdminMemberApiTest {

	private static final long BASIC_PLAN = 1L;
	private static final long BOOST_PLAN = 2L;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private CompanyRepository companyRepository;

	@Autowired
	private SubscriptionRepository subscriptionRepository;

	@Autowired
	private MemberAdminMemoRepository memberAdminMemoRepository;

	@Autowired
	private MemberStatusHistoryRepository memberStatusHistoryRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private JwtProvider jwtProvider;

	private Long admin;

	@BeforeEach
	void setUp() {
		admin = saveMember("admin@test.com", "01096100000", "관리자", MemberType.GENERAL, null);
		jdbcTemplate.update("UPDATE Member SET role = 'ADMIN' WHERE memberId = ?", admin);
	}

	@AfterEach
	void cleanUp() {
		memberAdminMemoRepository.deleteAllInBatch();
		memberStatusHistoryRepository.deleteAllInBatch();
		subscriptionRepository.deleteAllInBatch();
		companyRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	@Test
	void 관리자가_아니면_403_로그인하지_않으면_401() throws Exception {
		Long user = saveMember("user@test.com", "01096100001", "김회원", MemberType.GENERAL, null);

		mockMvc.perform(get("/api/v1/admin/members").header(HttpHeaders.AUTHORIZATION, bearer(user, "USER")))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/v1/admin/members/summary").header(HttpHeaders.AUTHORIZATION, bearer(user, "USER")))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/v1/admin/members")).andExpect(status().isUnauthorized());
	}

	@Test
	void 현황은_탈퇴와_관리자를_빼고_정지를_포함하며_이용_중_이용권을_플랜별로_센다() throws Exception {
		saveMember("g1@test.com", "01096100011", "일반정상", MemberType.GENERAL, null);
		saveMember("g2@test.com", "01096100012", "일반정지", MemberType.GENERAL,
			m -> m.changeStatus(MemberStatus.SUSPENDED));
		saveMember("g3@test.com", "01096100013", "일반탈퇴", MemberType.GENERAL, m -> m.withdraw(LocalDateTime.now()));

		Long basicPaid = saveMember("c1@test.com", "01096100021", "유료", MemberType.COMPANY, null);
		saveSubscription(basicPaid, BASIC_PLAN, LocalDate.now(), null);
		Long boostFree = saveMember("c2@test.com", "01096100022", "무료", MemberType.COMPANY,
			m -> m.changeStatus(MemberStatus.SUSPENDED));
		Long free = saveSubscription(boostFree, BOOST_PLAN, LocalDate.now(), null);
		jdbcTemplate.update("UPDATE Subscription SET grantType = 'ADMIN_FREE' WHERE subscriptionId = ?", free);
		Long cancelScheduled = saveMember("c3@test.com", "01096100023", "해지예약", MemberType.COMPANY, null);
		saveSubscription(cancelScheduled, BASIC_PLAN, LocalDate.now(), Subscription::scheduleCancel);
		Long expired = saveMember("c4@test.com", "01096100024", "만료", MemberType.COMPANY, null);
		saveSubscription(expired, BASIC_PLAN, LocalDate.now(), Subscription::expire);
		Long cancelEnded = saveMember("c5@test.com", "01096100025", "해지끝", MemberType.COMPANY, null);
		saveSubscription(cancelEnded, BOOST_PLAN, LocalDate.now().minusMonths(2), Subscription::scheduleCancel);
		saveMember("c6@test.com", "01096100026", "미보유", MemberType.COMPANY, null);
		Long withdrawn = saveMember("c7@test.com", "01096100027", "탈퇴기업", MemberType.COMPANY, null);
		saveSubscription(withdrawn, BASIC_PLAN, LocalDate.now(), null);
		withdraw(withdrawn);

		mockMvc.perform(get("/api/v1/admin/members/summary").header(HttpHeaders.AUTHORIZATION, adminBearer()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.generalCount").value(2))
			.andExpect(jsonPath("$.data.companyCount").value(6))
			.andExpect(jsonPath("$.data.companyPlans.length()").value(3))
			.andExpect(jsonPath("$.data.companyPlans[0].code").value("BASIC"))
			.andExpect(jsonPath("$.data.companyPlans[0].monthlyPrice").value(29000))
			.andExpect(jsonPath("$.data.companyPlans[0].memberCount").value(2))
			.andExpect(jsonPath("$.data.companyPlans[1].code").value("BOOST"))
			.andExpect(jsonPath("$.data.companyPlans[1].memberCount").value(1))
			.andExpect(jsonPath("$.data.companyPlans[2].code").value("PARTNER"))
			.andExpect(jsonPath("$.data.companyPlans[2].monthlyPrice").value(nullValue()))
			.andExpect(jsonPath("$.data.companyPlans[2].memberCount").value(0))
			.andExpect(jsonPath("$.data.noSubscriptionCount").value(3));
	}

	@Test
	void 목록은_기본으로_탈퇴와_관리자를_빼고_최신_순이며_업체명과_이용권을_보여준다() throws Exception {
		Long general = saveMember("g1@test.com", "01096100011", "김일반", MemberType.GENERAL, null);
		Long company = saveMember("c1@test.com", "01096100021", "이기업", MemberType.COMPANY, null);
		saveCompany(company, "팩허브포장");
		Long free = saveSubscription(company, BOOST_PLAN, LocalDate.now(), null);
		jdbcTemplate.update("UPDATE Subscription SET grantType = 'ADMIN_FREE' WHERE subscriptionId = ?", free);
		Long noCompany = saveMember("c2@test.com", "01096100022", "박미등록", MemberType.COMPANY, null);
		Long withdrawn = saveMember("g2@test.com", "01096100012", "탈퇴", MemberType.GENERAL, null);
		withdraw(withdrawn);

		members("")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(3))
			.andExpect(jsonPath("$.data.page").value(1))
			.andExpect(jsonPath("$.data.size").value(10))
			.andExpect(jsonPath("$.data.content[0].memberId").value(noCompany))
			.andExpect(jsonPath("$.data.content[0].companyName").value(nullValue()))
			.andExpect(jsonPath("$.data.content[0].subscription").value(nullValue()))
			.andExpect(jsonPath("$.data.content[1].memberId").value(company))
			.andExpect(jsonPath("$.data.content[1].memberType").value("COMPANY"))
			.andExpect(jsonPath("$.data.content[1].name").value("이기업"))
			.andExpect(jsonPath("$.data.content[1].companyName").value("팩허브포장"))
			.andExpect(jsonPath("$.data.content[1].status").value("ACTIVE"))
			.andExpect(jsonPath("$.data.content[1].subscription.planName").value("PackHub Boost"))
			.andExpect(jsonPath("$.data.content[1].subscription.monthlyPrice").value(79000))
			.andExpect(jsonPath("$.data.content[1].subscription.billingCycle").value("MONTHLY"))
			.andExpect(jsonPath("$.data.content[1].subscription.grantType").value("ADMIN_FREE"))
			.andExpect(jsonPath("$.data.content[2].memberId").value(general))
			.andExpect(jsonPath("$.data.content[2].memberType").value("GENERAL"))
			.andExpect(jsonPath("$.data.content[2].subscription").value(nullValue()));
	}

	@Test
	void 만료된_이용권은_목록에서_미보유로_보인다() throws Exception {
		Long company = saveMember("c1@test.com", "01096100021", "이기업", MemberType.COMPANY, null);
		saveSubscription(company, BASIC_PLAN, LocalDate.now(), Subscription::expire);

		members("")
			.andExpect(jsonPath("$.data.content[0].memberId").value(company))
			.andExpect(jsonPath("$.data.content[0].subscription").value(nullValue()));
	}

	@Test
	void 필터로_유형과_상태를_거른다() throws Exception {
		Long general = saveMember("g1@test.com", "01096100011", "일반정상", MemberType.GENERAL, null);
		Long suspended = saveMember("g2@test.com", "01096100012", "일반정지", MemberType.GENERAL,
			m -> m.changeStatus(MemberStatus.SUSPENDED));
		Long company = saveMember("c1@test.com", "01096100021", "기업정상", MemberType.COMPANY, null);
		Long generalWithdrawn = saveMember("g3@test.com", "01096100013", "일반탈퇴", MemberType.GENERAL, null);
		withdraw(generalWithdrawn);
		Long companyWithdrawn = saveMember("c2@test.com", "01096100022", "기업탈퇴", MemberType.COMPANY, null);
		withdraw(companyWithdrawn);

		assertThat(memberIds("filter=GENERAL")).containsExactly(suspended, general);
		assertThat(memberIds("filter=COMPANY")).containsExactly(company);
		assertThat(memberIds("filter=SUSPENDED")).containsExactly(suspended);
		assertThat(memberIds("filter=ACTIVE")).containsExactly(company, general);
		assertThat(memberIds("filter=WITHDRAWN")).containsExactly(companyWithdrawn, generalWithdrawn);
		assertThat(memberIds("")).containsExactly(company, suspended, general);
	}

	@Test
	void 검색어는_회원_이름과_삭제되지_않은_업체명에서_찾는다() throws Exception {
		Long byName = saveMember("g1@test.com", "01096100011", "포장왕김씨", MemberType.GENERAL, null);
		Long byCompany = saveMember("c1@test.com", "01096100021", "이기업", MemberType.COMPANY, null);
		saveCompany(byCompany, "대한포장");
		Long deletedCompany = saveMember("c2@test.com", "01096100022", "박기업", MemberType.COMPANY, null);
		Company deleted = saveCompany(deletedCompany, "삭제된포장");
		deleted.delete(LocalDateTime.now());
		companyRepository.save(deleted);
		saveMember("g2@test.com", "01096100012", "무관", MemberType.GENERAL, null);

		assertThat(memberIds("keyword=포장")).containsExactly(byCompany, byName);
		assertThat(memberIds("keyword=이기업")).containsExactly(byCompany);
		assertThat(memberIds("keyword=%")).isEmpty();
		members("filter=COMPANY")
			.andExpect(jsonPath("$.data.content[0].memberId").value(deletedCompany))
			.andExpect(jsonPath("$.data.content[0].companyName").value(nullValue()));
	}

	@Test
	void 페이지를_나눠서_준다() throws Exception {
		Long first = saveMember("g1@test.com", "01096100011", "첫째", MemberType.GENERAL, null);
		saveMember("g2@test.com", "01096100012", "둘째", MemberType.GENERAL, null);
		saveMember("g3@test.com", "01096100013", "셋째", MemberType.GENERAL, null);

		members("page=2&size=2")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.page").value(2))
			.andExpect(jsonPath("$.data.size").value(2))
			.andExpect(jsonPath("$.data.totalElements").value(3))
			.andExpect(jsonPath("$.data.totalPages").value(2))
			.andExpect(jsonPath("$.data.content.length()").value(1))
			.andExpect(jsonPath("$.data.content[0].memberId").value(first));
		members("size=51").andExpect(status().isBadRequest());
		members("filter=UNKNOWN").andExpect(status().isBadRequest());
	}

	@Test
	void 팝업은_회원_정보와_업체명을_주고_메모가_없으면_null() throws Exception {
		Long company = saveMember("c1@test.com", "01096100021", "이기업", MemberType.COMPANY, null);
		saveCompany(company, "팩허브포장");

		member(company)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.memberId").value(company))
			.andExpect(jsonPath("$.data.memberType").value("COMPANY"))
			.andExpect(jsonPath("$.data.name").value("이기업"))
			.andExpect(jsonPath("$.data.companyName").value("팩허브포장"))
			.andExpect(jsonPath("$.data.status").value("ACTIVE"))
			.andExpect(jsonPath("$.data.memo").value(nullValue()));
		member(admin).andExpect(status().isNotFound());
		member(999_999L).andExpect(status().isNotFound());
	}

	@Test
	void 정지하면_상태와_이력이_바뀌고_사유가_메모로_남는다() throws Exception {
		Long member = saveMember("g1@test.com", "01096100011", "김일반", MemberType.GENERAL, null);

		saveAccount(member, "SUSPENDED", "스팸 게시글 반복 등록")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("SUSPENDED"))
			.andExpect(jsonPath("$.data.memo.content").value("스팸 게시글 반복 등록"))
			.andExpect(jsonPath("$.data.memo.updatedByName").value("관리자"))
			.andExpect(jsonPath("$.data.memo.updatedAt").exists());

		assertThat(memberRepository.findById(member).orElseThrow().getStatus()).isEqualTo(MemberStatus.SUSPENDED);
		List<MemberStatusHistory> histories =
			memberStatusHistoryRepository.findByMemberIdOrderByMemberStatusHistoryIdDesc(member);
		assertThat(histories).hasSize(1);
		assertThat(histories.get(0).getReason()).isEqualTo("스팸 게시글 반복 등록");
		assertThat(histories.get(0).getChangedBy()).isEqualTo(admin);

		saveAccount(member, "ACTIVE", "소명 확인")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("ACTIVE"))
			.andExpect(jsonPath("$.data.memo.content").value("소명 확인"));
		assertThat(memberStatusHistoryRepository.findByMemberIdOrderByMemberStatusHistoryIdDesc(member)).hasSize(2);
	}

	@Test
	void 상태가_그대로면_사유만_덮어쓰고_비우면_메모를_지운다() throws Exception {
		Long member = saveMember("g1@test.com", "01096100011", "김일반", MemberType.GENERAL, null);

		saveAccount(member, "ACTIVE", "  첫 메모  ").andExpect(status().isOk());
		saveAccount(member, "ACTIVE", "초기 입점 기업 무료 이용 지원").andExpect(status().isOk());

		List<MemberAdminMemo> memos = memberAdminMemoRepository.findAll();
		assertThat(memos).hasSize(1);
		assertThat(memos.get(0).getMemo()).isEqualTo("초기 입점 기업 무료 이용 지원");
		member(member).andExpect(jsonPath("$.data.memo.content").value("초기 입점 기업 무료 이용 지원"));
		assertThat(memberStatusHistoryRepository.findByMemberIdOrderByMemberStatusHistoryIdDesc(member)).isEmpty();

		saveAccount(member, "ACTIVE", "").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.memo").value(nullValue()));
		assertThat(memberAdminMemoRepository.findAll()).isEmpty();
	}

	@Test
	void 상태를_바꾸는데_사유가_없거나_길면_400이고_아무것도_바뀌지_않는다() throws Exception {
		Long member = saveMember("g1@test.com", "01096100011", "김일반", MemberType.GENERAL, null);

		saveAccount(member, "SUSPENDED", "").andExpect(status().isBadRequest());
		saveAccount(member, "ACTIVE", "가".repeat(501)).andExpect(status().isBadRequest());
		mockMvc.perform(put("/api/v1/admin/members/" + member + "/account")
				.header(HttpHeaders.AUTHORIZATION, adminBearer())
				.contentType(MediaType.APPLICATION_JSON).content("{\"reason\": \"사유\"}"))
			.andExpect(status().isBadRequest());

		assertThat(memberRepository.findById(member).orElseThrow().getStatus()).isEqualTo(MemberStatus.ACTIVE);
		assertThat(memberAdminMemoRepository.findAll()).isEmpty();
	}

	@Test
	void 삭제와_탈퇴한_회원은_409_관리자_계정과_없는_회원은_404() throws Exception {
		Long member = saveMember("g1@test.com", "01096100011", "김일반", MemberType.GENERAL, null);
		Long withdrawn = saveMember("g2@test.com", "01096100012", "탈퇴", MemberType.GENERAL, null);
		withdraw(withdrawn);

		saveAccount(member, "WITHDRAWN", "강제 탈퇴").andExpect(status().isConflict());
		saveAccount(withdrawn, "ACTIVE", "복구").andExpect(status().isConflict());
		saveAccount(withdrawn, "WITHDRAWN", "메모만").andExpect(status().isConflict());
		saveAccount(admin, "SUSPENDED", "관리자 정지").andExpect(status().isNotFound());
		saveAccount(999_999L, "SUSPENDED", "없음").andExpect(status().isNotFound());

		assertThat(memberRepository.findById(member).orElseThrow().getStatus()).isEqualTo(MemberStatus.ACTIVE);
		assertThat(memberAdminMemoRepository.findAll()).isEmpty();
	}

	@Test
	void 두_관리자가_같은_회원의_첫_메모를_동시에_저장해도_둘_다_성공하고_메모는_하나다() throws Exception {
		Long member = saveMember("g1@test.com", "01096100011", "김일반", MemberType.GENERAL, null);
		for (int round = 0; round < 5; round++) {
			memberAdminMemoRepository.deleteAllInBatch();
			CountDownLatch start = new CountDownLatch(1);
			List<CompletableFuture<Integer>> saves = List.of("메모 A", "메모 B").stream()
				.map(memo -> CompletableFuture.supplyAsync(() -> {
					try {
						start.await();
						return saveAccount(member, "ACTIVE", memo).andReturn().getResponse().getStatus();
					} catch (Exception e) {
						throw new IllegalStateException(e);
					}
				}))
				.toList();
			start.countDown();

			assertThat(saves.stream().map(CompletableFuture::join).toList()).containsExactly(200, 200);
			assertThat(memberAdminMemoRepository.findAll()).hasSize(1);
		}
	}

	@Test
	void 일반_사용자는_팝업과_저장을_쓸_수_없다() throws Exception {
		Long user = saveMember("g1@test.com", "01096100011", "김일반", MemberType.GENERAL, null);

		mockMvc.perform(get("/api/v1/admin/members/" + user).header(HttpHeaders.AUTHORIZATION, bearer(user, "USER")))
			.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/v1/admin/members/" + user + "/account")
				.header(HttpHeaders.AUTHORIZATION, bearer(user, "USER"))
				.contentType(MediaType.APPLICATION_JSON).content(accountBody("ACTIVE", "메모")))
			.andExpect(status().isForbidden());
	}

	private ResultActions member(Long memberId) throws Exception {
		return mockMvc.perform(get("/api/v1/admin/members/" + memberId)
			.header(HttpHeaders.AUTHORIZATION, adminBearer()));
	}

	private ResultActions saveAccount(Long memberId, String status, String reason) throws Exception {
		return mockMvc.perform(put("/api/v1/admin/members/" + memberId + "/account")
			.header(HttpHeaders.AUTHORIZATION, adminBearer())
			.contentType(MediaType.APPLICATION_JSON).content(accountBody(status, reason)));
	}

	private String accountBody(String status, String reason) {
		return "{\"status\": \"%s\", \"reason\": \"%s\"}".formatted(status, reason);
	}

	private ResultActions members(String query) throws Exception {
		return mockMvc.perform(get("/api/v1/admin/members?" + query)
			.header(HttpHeaders.AUTHORIZATION, adminBearer()));
	}

	private List<Long> memberIds(String query) throws Exception {
		String body = members(query).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		List<Number> ids = JsonPath.read(body, "$.data.content[*].memberId");
		return ids.stream().map(Number::longValue).toList();
	}

	private String adminBearer() {
		return bearer(admin, "ADMIN");
	}

	private String bearer(Long memberId, String role) {
		return "Bearer " + jwtProvider.createAccessToken(memberId, role);
	}

	private Long saveMember(String email, String phone, String name, MemberType type, Consumer<Member> change) {
		Member member = memberRepository.save(Member.signUp(email, "encoded", name, phone, type));
		if (change != null) {
			change.accept(member);
			memberRepository.save(member);
		}
		return member.getMemberId();
	}

	private void withdraw(Long memberId) {
		Member member = memberRepository.findById(memberId).orElseThrow();
		member.withdraw(LocalDateTime.now());
		memberRepository.save(member);
	}

	private Company saveCompany(Long memberId, String name) {
		return companyRepository.save(Company.builder()
			.memberId(memberId).name(name).industry("연포장").products("파우치").businessHours("09:00 - 18:00")
			.contactPhone("02-1234-5678").address("경기 안산시 단원구 1").representativeName("최업체")
			.foundedDate(LocalDate.of(2015, 3, 2)).employeeCount(12).description("소개").build());
	}

	private Long saveSubscription(Long memberId, Long planId, LocalDate start, Consumer<Subscription> change) {
		Subscription subscription = Subscription.startPaid(memberId, planId, BillingCycle.MONTHLY, start, null);
		if (change != null) {
			change.accept(subscription);
		}
		return subscriptionRepository.save(subscription).getSubscriptionId();
	}
}
