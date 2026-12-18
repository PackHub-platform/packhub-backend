package com.example.packhub.domain.subscription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.business.entity.BusinessVerification;
import com.example.packhub.domain.business.repository.BusinessVerificationRepository;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.subscription.entity.BillingCycle;
import com.example.packhub.domain.subscription.entity.CardKind;
import com.example.packhub.domain.subscription.entity.Payment;
import com.example.packhub.domain.subscription.entity.PaymentMethod;
import com.example.packhub.domain.subscription.entity.PaymentStatus;
import com.example.packhub.domain.subscription.entity.Subscription;
import com.example.packhub.domain.subscription.entity.SubscriptionStatus;
import com.example.packhub.domain.subscription.repository.PartnerConsultationRepository;
import com.example.packhub.domain.subscription.repository.PaymentMethodRepository;
import com.example.packhub.domain.subscription.repository.PaymentRepository;
import com.example.packhub.domain.subscription.repository.SubscriptionRepository;
import com.example.packhub.domain.subscription.service.BillingKeyEncryptor;
import com.example.packhub.domain.subscription.service.PaymentReconcileScheduler;
import com.example.packhub.domain.subscription.service.SubscriptionRenewalScheduler;
import com.example.packhub.domain.subscription.service.SubscriptionService;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import com.example.packhub.global.security.jwt.JwtProvider;
import com.example.packhub.global.toss.TossPaymentsClient;
import com.example.packhub.global.toss.TossPaymentsException;
import com.example.packhub.global.toss.dto.TossBilling;
import com.example.packhub.global.toss.dto.TossCard;
import com.example.packhub.global.toss.dto.TossPayment;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 결제 요청은 재시도를 위해 트랜잭션 밖에서 저장되므로(테스트 롤백 불가) 테스트마다 데이터를 직접 지운다.
 * 토스페이먼츠는 가짜(TossPaymentsClient mock)로 바꾸고, 기본은 빌링키 발급·결제 승인 모두 성공이다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SubscriptionApiTest {

	private static final long BASIC = 1L;
	private static final long BOOST = 2L;
	private static final long PARTNER = 3L;
	private static final String AUTH_KEY = "bln_test_auth_key";
	private static final String BILLING_KEY = "Z_t5vOvQxrj4499PeiJcjen28-V2RyqgYTwN44Rdzk0=";
	private static final String PAYMENT_KEY = "tviva20261208150000test1";
	private static final String RECEIPT_URL = "https://dashboard.tosspayments.com/receipt/test";
	private static final TossCard HYUNDAI_CREDIT = new TossCard("61", "43301234****123*", "신용");
	private static final String NEW_AUTH_KEY = "bln_test_new_auth_key";
	private static final String NEW_BILLING_KEY = "new_billing_key_for_card_change";
	private static final TossCard SHINHAN_CHECK = new TossCard("41", "94561234****456*", "체크");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private PaymentRepository paymentRepository;

	@Autowired
	private SubscriptionRepository subscriptionRepository;

	@Autowired
	private PartnerConsultationRepository partnerConsultationRepository;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private BusinessVerificationRepository businessVerificationRepository;

	@Autowired
	private PaymentMethodRepository paymentMethodRepository;

	/** 실제 암호화를 쓰고, 카드 변경 롤백 테스트에서만 오류를 내게 한다 */
	@MockitoSpyBean
	private BillingKeyEncryptor billingKeyEncryptor;

	@Autowired
	private JwtProvider jwtProvider;

	@Autowired
	private SubscriptionService subscriptionService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PlatformTransactionManager transactionManager;

	@MockitoBean
	private TossPaymentsClient tossPaymentsClient;

	/** 테스트 중에 스케줄러가 저절로 돌지 않게 한다. 다시 조회는 subscriptionService.reconcile을 직접 부른다 */
	@MockitoBean
	private PaymentReconcileScheduler paymentReconcileScheduler;

	/** 정기결제 스케줄러도 저절로 돌지 않게 한다. 테스트에서는 runRenewal()로 직접 돌린다 */
	@MockitoBean
	private SubscriptionRenewalScheduler subscriptionRenewalScheduler;

	/** 결제·상담은 기업회원만 할 수 있어서 테스트마다 회원을 실제로 저장한다 */
	private Long company;
	private Long otherCompany;
	private Long general;

	@BeforeEach
	void setUp() {
		company = saveMember("sub-company@test.com", "010-9000-0001", MemberType.COMPANY);
		otherCompany = saveMember("sub-company2@test.com", "010-9000-0002", MemberType.COMPANY);
		general = saveMember("sub-general@test.com", "010-9000-0003", MemberType.GENERAL);

		given(tossPaymentsClient.issueBillingKey(anyString(), anyString()))
			.willAnswer(invocation -> new TossBilling(invocation.getArgument(1), BILLING_KEY, HYUNDAI_CREDIT));
		given(tossPaymentsClient.approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any()))
			.willAnswer(invocation -> donePayment(invocation.getArgument(3), invocation.getArgument(2)));
	}

	@AfterEach
	void cleanUp() {
		paymentRepository.deleteAllInBatch();
		paymentMethodRepository.deleteAllInBatch();
		subscriptionRepository.deleteAllInBatch();
		partnerConsultationRepository.deleteAllInBatch();
		businessVerificationRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	@Test
	void 플랜_목록은_기초_데이터_3개를_순서대로_반환한다() throws Exception {
		mockMvc.perform(get("/api/v1/plans").header(HttpHeaders.AUTHORIZATION, bearer(general)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(3))
			.andExpect(jsonPath("$.data[0].code").value("BASIC"))
			.andExpect(jsonPath("$.data[0].monthlyPrice").value(29000))
			.andExpect(jsonPath("$.data[0].isConsultOnly").value(false))
			.andExpect(jsonPath("$.data[2].code").value("PARTNER"))
			.andExpect(jsonPath("$.data[2].isConsultOnly").value(true));
	}

	@Test
	void 결제_요청은_결제_대기_주문을_저장하고_금액과_주문번호를_반환한다() throws Exception {
		String orderNo = orderNo(order(company, BASIC, "YEARLY", true)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.planName").value("PackHub Basic"))
			.andExpect(jsonPath("$.data.billingCycle").value("YEARLY"))
			.andExpect(jsonPath("$.data.amount").value(290000)));

		Payment saved = findPayment(orderNo);
		assertThat(saved.getStatus()).isEqualTo(PaymentStatus.PENDING);
		assertThat(saved.getMemberId()).isEqualTo(company);
		assertThat(saved.getAmount()).isEqualTo(290000L);
		assertThat(saved.getSubscriptionId()).isNull();
	}

	@Test
	void 주문번호는_오늘_날짜와_000001부터_이어지는_번호다() throws Exception {
		String today = "PH-" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-";

		assertThat(orderNo(order(company, BASIC, "MONTHLY", true))).isEqualTo(today + "000001");
		assertThat(orderNo(order(otherCompany, BASIC, "MONTHLY", true))).isEqualTo(today + "000002");
	}

	@Test
	void 파트너_플랜은_결제할_수_없다() throws Exception {
		order(company, PARTNER, "MONTHLY", true)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("CONSULT_ONLY_PLAN"));
	}

	@Test
	void 필수_동의를_하지_않으면_결제_요청이_실패한다() throws Exception {
		order(company, BASIC, "MONTHLY", false)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
	}

	@Test
	void 없는_플랜은_404() throws Exception {
		order(company, 999L, "MONTHLY", true)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("PLAN_NOT_FOUND"));
	}

	@Test
	void 토큰이_없으면_401() throws Exception {
		mockMvc.perform(get("/api/v1/subscriptions/me"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 이용권이_없으면_현재_이용권_조회의_data가_없다() throws Exception {
		mockMvc.perform(get("/api/v1/subscriptions/me").header(HttpHeaders.AUTHORIZATION, bearer(company)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data").doesNotExist());
	}

	@Test
	void 결제_승인_후_현재_이용권에_ACTIVE로_조회된다() throws Exception {
		LocalDate today = LocalDate.now();
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));

		confirm(company, orderNo)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.orderNo").value(orderNo))
			.andExpect(jsonPath("$.data.amount").value(29000))
			.andExpect(jsonPath("$.data.methodSummary").value("현대카드 · 123*"))
			.andExpect(jsonPath("$.data.periodStart").value(today.toString()))
			.andExpect(jsonPath("$.data.periodEnd").value(today.plusMonths(1).minusDays(1).toString()));

		Payment paid = findPayment(orderNo);
		assertThat(paid.getStatus()).isEqualTo(PaymentStatus.PAID);
		assertThat(paid.getSubscriptionId()).isNotNull();
		assertThat(paid.getPgTransactionId()).isEqualTo(PAYMENT_KEY);
		assertThat(paid.getReceiptUrl()).isEqualTo(RECEIPT_URL);
		assertThat(paid.getPaymentMethodId()).isNotNull();

		mockMvc.perform(get("/api/v1/subscriptions/me").header(HttpHeaders.AUTHORIZATION, bearer(company)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("ACTIVE"))
			.andExpect(jsonPath("$.data.plan.code").value("BASIC"))
			.andExpect(jsonPath("$.data.price").value(29000))
			.andExpect(jsonPath("$.data.nextBillingAmount").value(29000))
			.andExpect(jsonPath("$.data.nextBillingDate").value(today.plusMonths(1).toString()))
			.andExpect(jsonPath("$.data.autoRenew").value(true))
			.andExpect(jsonPath("$.data.paymentMethod.cardBrand").value("현대카드"))
			.andExpect(jsonPath("$.data.paymentMethod.cardLast4").value("123*"))
			.andExpect(jsonPath("$.data.recentPayments.length()").value(1))
			.andExpect(jsonPath("$.data.recentPayments[0].status").value("PAID"));
	}

	@Test
	void 최근_결제_내역에는_결제_대기_주문이_보이지_않는다() throws Exception {
		order(company, BASIC, "MONTHLY", true);                         // 결제창을 닫아 대기로 남은 주문
		String paidOrderNo = orderNo(order(company, BASIC, "MONTHLY", true));
		confirm(company, paidOrderNo).andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/subscriptions/me").header(HttpHeaders.AUTHORIZATION, bearer(company)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.recentPayments.length()").value(1))
			.andExpect(jsonPath("$.data.recentPayments[0].orderNo").value(paidOrderNo))
			.andExpect(jsonPath("$.data.recentPayments[0].status").value("PAID"));
	}

	@Test
	void 이용권이_있으면_다시_결제할_수_없다() throws Exception {
		String first = orderNo(order(company, BASIC, "MONTHLY", true));
		String second = orderNo(order(company, BASIC, "MONTHLY", true));
		confirm(company, first).andExpect(status().isOk());

		order(company, BASIC, "MONTHLY", true)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("SUBSCRIPTION_ALREADY_ACTIVE"));
		confirm(company, second)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("SUBSCRIPTION_ALREADY_ACTIVE"));
	}

	@Test
	void 결제_승인_도중_예상_밖_오류가_나도_주문과_카드가_남아_결제_확인에서_이용권을_만든다() throws Exception {
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));
		// 토스는 결제했지만 응답을 처리하다 TossPaymentsException이 아닌 오류가 난 경우 (응답 형식 오류, 서버 중단 등)
		willThrow(new IllegalStateException("응답을 읽지 못했다"))
			.given(tossPaymentsClient).approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any());

		confirm(company, orderNo)
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("PAYMENT_RESULT_UNKNOWN"));

		Payment unconfirmed = findPayment(orderNo);
		assertThat(unconfirmed.getStatus()).isEqualTo(PaymentStatus.UNCONFIRMED); // 결제 전에 커밋해 둔 주문
		assertThat(unconfirmed.getPaymentMethodId()).isNotNull();                 // 카드(빌링키)도 남아 있다
		assertThat(subscriptionRepository.count()).isZero();

		given(tossPaymentsClient.findPaymentByOrderId(orderNo)).willReturn(Optional.of(donePayment(orderNo, 29000L)));
		subscriptionService.reconcile(orderNo);

		assertThat(findPayment(orderNo).getStatus()).isEqualTo(PaymentStatus.PAID);
		assertThat(subscriptionRepository.count()).isEqualTo(1);
	}

	@Test
	void 같은_회원이_다른_주문_두_개를_동시에_승인해도_한_번만_결제된다() throws Exception {
		// 토스 승인이 0.5초 걸리게 해서 두 요청이 겹치게 만든다
		given(tossPaymentsClient.approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any()))
			.willAnswer(invocation -> {
				Thread.sleep(500);
				return donePayment(invocation.getArgument(3), invocation.getArgument(2));
			});
		String first = orderNo(order(company, BASIC, "MONTHLY", true));
		String second = orderNo(order(company, BASIC, "MONTHLY", true));

		CompletableFuture<Integer> firstStatus = CompletableFuture.supplyAsync(() -> confirmStatus(company, first));
		CompletableFuture<Integer> secondStatus = CompletableFuture.supplyAsync(() -> confirmStatus(company, second));

		assertThat(List.of(firstStatus.get(10, TimeUnit.SECONDS), secondStatus.get(10, TimeUnit.SECONDS)))
			.containsExactlyInAnyOrder(200, 409);
		verify(tossPaymentsClient, times(1)).approveBilling(anyString(), anyString(), anyLong(), anyString(),
			anyString(), any());
		assertThat(subscriptionRepository.count()).isEqualTo(1);
	}

	@Test
	void 이미_처리된_주문은_다시_승인할_수_없다() throws Exception {
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));
		confirm(company, orderNo).andExpect(status().isOk());

		confirm(company, orderNo)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("ORDER_ALREADY_PROCESSED"));
	}

	@Test
	void 다른_회원의_주문과_없는_주문은_404() throws Exception {
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));

		confirm(otherCompany, orderNo)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("ORDER_NOT_FOUND"));
		confirm(company, "PH-20000101-000001")
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("ORDER_NOT_FOUND"));
	}

	@Test
	void 결제_요청은_토스_customerKey를_주고_같은_회원에게는_같은_값을_준다() throws Exception {
		String first = customerKey(order(company, BASIC, "MONTHLY", true).andExpect(status().isOk()));
		String second = customerKey(order(company, BASIC, "YEARLY", true).andExpect(status().isOk()));
		String other = customerKey(order(otherCompany, BASIC, "MONTHLY", true).andExpect(status().isOk()));

		assertThat(first).hasSizeGreaterThanOrEqualTo(22).isEqualTo(second).isNotEqualTo(other);
		assertThat(memberRepository.findCustomerKey(company)).contains(first);
	}

	@Test
	void 결제_승인은_빌링키를_발급받아_저장된_주문_금액으로_결제하고_빌링키를_암호화해_저장한다() throws Exception {
		String orderResponse = order(company, BASIC, "MONTHLY", true).andReturn().getResponse().getContentAsString();
		String orderNo = JsonPath.read(orderResponse, "$.data.orderNo");
		String customerKey = JsonPath.read(orderResponse, "$.data.customerKey");

		confirm(company, orderNo).andExpect(status().isOk());

		verify(tossPaymentsClient).issueBillingKey(AUTH_KEY, customerKey);
		verify(tossPaymentsClient).approveBilling(BILLING_KEY, customerKey, 29000L, orderNo,
			"PackHub Basic 월간 이용권", null);
		PaymentMethod method = paymentMethodRepository.findAll().get(0);
		assertThat(method.getMemberId()).isEqualTo(company);
		assertThat(method.getPgBillingKey()).isNotEqualTo(BILLING_KEY);
		assertThat(billingKeyEncryptor.decrypt(method.getPgBillingKey())).isEqualTo(BILLING_KEY);
		assertThat(method.getCardKind()).isEqualTo(CardKind.CREDIT);
		assertThat(subscriptionRepository.findAll().get(0).getPaymentMethodId())
			.isEqualTo(method.getPaymentMethodId());
	}

	@Test
	void 빌링키_발급이_거절되면_주문이_실패로_남고_토스_안내_문구를_준다() throws Exception {
		given(tossPaymentsClient.issueBillingKey(anyString(), anyString()))
			.willThrow(TossPaymentsException.rejected("REJECT_CARD_COMPANY", "카드 정보를 다시 확인해주세요.", 400));
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));

		confirm(company, orderNo)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("PAYMENT_FAILED"))
			.andExpect(jsonPath("$.error.message").value("카드 정보를 다시 확인해주세요."));

		Payment failed = findPayment(orderNo);
		assertThat(failed.getStatus()).isEqualTo(PaymentStatus.FAILED);
		assertThat(failed.getFailureReason()).isEqualTo("카드 정보를 다시 확인해주세요.");
		verify(tossPaymentsClient, never()).approveBilling(anyString(), anyString(), anyLong(), anyString(),
			anyString(), any());
		assertThat(subscriptionRepository.count()).isZero();
		assertThat(paymentMethodRepository.count()).isZero();
	}

	@Test
	void 결제_승인이_거절되면_주문이_실패로_남고_빌링키를_지운다() throws Exception {
		given(tossPaymentsClient.approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any()))
			.willThrow(TossPaymentsException.rejected("REJECT_CARD_PAYMENT", "한도초과 혹은 잔액부족으로 결제에 실패했습니다.",
				403));
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));

		confirm(company, orderNo)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("PAYMENT_FAILED"))
			.andExpect(jsonPath("$.error.message").value("한도초과 혹은 잔액부족으로 결제에 실패했습니다."));

		assertThat(findPayment(orderNo).getStatus()).isEqualTo(PaymentStatus.FAILED);
		verify(tossPaymentsClient).deleteBillingKey(BILLING_KEY);
		assertThat(subscriptionRepository.count()).isZero();
		// 빌링키를 발급받자마자 카드를 저장하므로 행은 있고, 실패하면 소프트 삭제된다
		assertThat(paymentMethodRepository.findAll()).singleElement()
			.satisfies(method -> assertThat(method.getDeletedAt()).isNotNull());
	}

	@Test
	void 실패한_주문은_다시_승인할_수_없다() throws Exception {
		given(tossPaymentsClient.issueBillingKey(anyString(), anyString()))
			.willThrow(TossPaymentsException.rejected("REJECT_CARD_COMPANY", "카드 정보를 다시 확인해주세요.", 400));
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));
		confirm(company, orderNo).andExpect(status().isBadRequest());

		confirm(company, orderNo)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("ORDER_ALREADY_PROCESSED"));
	}

	@Test
	void 승인_결과를_모르면_주문번호로_조회해_승인됐으면_성공으로_처리한다() throws Exception {
		given(tossPaymentsClient.approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any()))
			.willThrow(TossPaymentsException.noResponse("결제사 응답이 없습니다.", null));
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));
		given(tossPaymentsClient.findPaymentByOrderId(orderNo)).willReturn(Optional.of(donePayment(orderNo, 29000L)));

		confirm(company, orderNo).andExpect(status().isOk());

		Payment paid = findPayment(orderNo);
		assertThat(paid.getStatus()).isEqualTo(PaymentStatus.PAID);
		assertThat(paid.getPgTransactionId()).isEqualTo(PAYMENT_KEY);
		verify(tossPaymentsClient, never()).deleteBillingKey(anyString());
	}

	@Test
	void 승인_결과를_모르고_조회해도_결제가_없으면_확인_필요로_남기고_빌링키를_지우지_않는다() throws Exception {
		String orderNo = unconfirmedOrder();

		assertThat(findPayment(orderNo).getStatus()).isEqualTo(PaymentStatus.UNCONFIRMED);
		verify(tossPaymentsClient, never()).deleteBillingKey(anyString());
		assertThat(paymentMethodRepository.findAll()).singleElement()
			.satisfies(method -> assertThat(method.getDeletedAt()).isNull());
		assertThat(subscriptionRepository.count()).isZero();
	}

	@Test
	void 승인_결과를_모르고_조회도_실패하면_확인_필요로_남긴다() throws Exception {
		given(tossPaymentsClient.approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any()))
			.willThrow(TossPaymentsException.noResponse("결제사 응답이 없습니다.", null));
		given(tossPaymentsClient.findPaymentByOrderId(anyString()))
			.willThrow(TossPaymentsException.noResponse("결제사 응답이 없습니다.", null));
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));

		confirm(company, orderNo)
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("PAYMENT_RESULT_UNKNOWN"));

		assertThat(findPayment(orderNo).getStatus()).isEqualTo(PaymentStatus.UNCONFIRMED);
		verify(tossPaymentsClient, never()).deleteBillingKey(anyString());
	}

	@Test
	void 승인_결과를_모르고_조회한_결제가_승인_실패면_실패로_처리하고_빌링키를_지운다() throws Exception {
		given(tossPaymentsClient.approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any()))
			.willThrow(TossPaymentsException.noResponse("결제사 응답이 없습니다.", null));
		given(tossPaymentsClient.findPaymentByOrderId(anyString()))
			.willAnswer(invocation -> Optional.of(tossPayment(invocation.getArgument(0), "ABORTED", 29000L)));
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));

		confirm(company, orderNo)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("PAYMENT_FAILED"));

		assertThat(findPayment(orderNo).getStatus()).isEqualTo(PaymentStatus.FAILED);
		verify(tossPaymentsClient).deleteBillingKey(BILLING_KEY);
	}

	@Test
	void 확인_필요_주문은_다시_조회해_승인됐으면_결제_완료와_이용권으로_확정한다() throws Exception {
		String orderNo = unconfirmedOrder();
		given(tossPaymentsClient.findPaymentByOrderId(orderNo)).willReturn(Optional.of(donePayment(orderNo, 29000L)));

		subscriptionService.reconcile(orderNo);

		Payment paid = findPayment(orderNo);
		assertThat(paid.getStatus()).isEqualTo(PaymentStatus.PAID);
		assertThat(paid.getPgTransactionId()).isEqualTo(PAYMENT_KEY);
		Subscription subscription = subscriptionRepository.findAll().get(0);
		assertThat(subscription.getMemberId()).isEqualTo(company);
		assertThat(subscription.getPaymentMethodId()).isEqualTo(paid.getPaymentMethodId());
		verify(tossPaymentsClient, never()).deleteBillingKey(anyString());
	}

	@Test
	void 확인_필요_주문이_10분이_지나도_토스에_없으면_실패로_확정하고_빌링키를_지운다() throws Exception {
		String orderNo = unconfirmedOrder();

		subscriptionService.reconcile(orderNo);
		assertThat(findPayment(orderNo).getStatus()).isEqualTo(PaymentStatus.UNCONFIRMED); // 10분이 안 됐으면 그대로

		unconfirmedSince(orderNo, LocalDateTime.now().minusMinutes(11));
		subscriptionService.reconcile(orderNo);

		assertThat(findPayment(orderNo).getStatus()).isEqualTo(PaymentStatus.FAILED);
		verify(tossPaymentsClient).deleteBillingKey(BILLING_KEY);
		assertThat(paymentMethodRepository.findAll()).singleElement()
			.satisfies(method -> assertThat(method.getDeletedAt()).isNotNull());
		assertThat(subscriptionRepository.count()).isZero();
	}

	@Test
	void 토스_결제_금액이_주문과_다르면_확정하지_않고_확인_필요로_남긴다() throws Exception {
		String orderNo = unconfirmedOrder();
		given(tossPaymentsClient.findPaymentByOrderId(orderNo)).willReturn(Optional.of(donePayment(orderNo, 1000L)));

		subscriptionService.reconcile(orderNo);

		assertThat(findPayment(orderNo).getStatus()).isEqualTo(PaymentStatus.UNCONFIRMED);
		verify(tossPaymentsClient, never()).deleteBillingKey(anyString());
		assertThat(subscriptionRepository.count()).isZero();
	}

	@Test
	void 확인_필요_주문이_있으면_새로_결제를_요청하거나_승인할_수_없다() throws Exception {
		String pendingOrderNo = orderNo(order(company, BASIC, "MONTHLY", true));
		unconfirmedOrder();

		order(company, BASIC, "MONTHLY", true)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PAYMENT_RESULT_PENDING"));
		confirm(company, pendingOrderNo)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PAYMENT_RESULT_PENDING"));
	}

	@Test
	void 스케줄러는_확인_필요_주문만_다시_조회한다() throws Exception {
		String unconfirmed = unconfirmedOrder();
		orderNo(order(otherCompany, BASIC, "MONTHLY", true)); // 결제 대기 주문은 대상이 아니다

		assertThat(subscriptionService.findUnconfirmedOrderNos()).containsExactly(unconfirmed);
	}

	@Test
	void 결제_내역은_결제_대기를_빼고_최근_순으로_페이지를_나눠_준다() throws Exception {
		String failed = failedOrder();
		orderNo(order(company, BASIC, "MONTHLY", true)); // 결제 대기는 빠진다
		String paid = orderNo(order(company, BASIC, "MONTHLY", true));
		confirm(company, paid).andExpect(status().isOk());
		confirm(otherCompany, orderNo(order(otherCompany, BASIC, "MONTHLY", true))).andExpect(status().isOk());

		payments(company, "?page=1&size=1")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content.length()").value(1))
			.andExpect(jsonPath("$.data.content[0].orderNo").value(paid))
			.andExpect(jsonPath("$.data.page").value(1))
			.andExpect(jsonPath("$.data.totalElements").value(2))
			.andExpect(jsonPath("$.data.totalPages").value(2));
		payments(company, "?page=2&size=1")
			.andExpect(jsonPath("$.data.content[0].orderNo").value(failed))
			.andExpect(jsonPath("$.data.content[0].status").value("FAILED"));
	}

	@Test
	void 결제_상세는_결제수단_이용기간_영수증을_준다() throws Exception {
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));
		confirm(company, orderNo).andExpect(status().isOk());
		Payment paid = findPayment(orderNo);

		payment(company, orderNo)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.orderNo").value(orderNo))
			.andExpect(jsonPath("$.data.planName").value("PackHub Basic"))
			.andExpect(jsonPath("$.data.billingCycle").value("MONTHLY"))
			.andExpect(jsonPath("$.data.amount").value(29000))
			.andExpect(jsonPath("$.data.status").value("PAID"))
			.andExpect(jsonPath("$.data.methodSummary").value("현대카드 · 123*"))
			.andExpect(jsonPath("$.data.orderedAt").isNotEmpty())
			.andExpect(jsonPath("$.data.paidAt").isNotEmpty())
			.andExpect(jsonPath("$.data.periodStart").value(paid.getPeriodStart().toString()))
			.andExpect(jsonPath("$.data.periodEnd").value(paid.getPeriodEnd().toString()))
			.andExpect(jsonPath("$.data.receiptUrl").value(RECEIPT_URL))
			.andExpect(jsonPath("$.data.failureReason").isEmpty());
	}

	@Test
	void 결제_상세는_실패_사유와_결제_대기_주문도_준다() throws Exception {
		String failed = failedOrder();
		String pending = orderNo(order(company, BASIC, "MONTHLY", true));

		payment(company, failed)
			.andExpect(jsonPath("$.data.status").value("FAILED"))
			.andExpect(jsonPath("$.data.failureReason").value("한도초과 혹은 잔액부족으로 결제에 실패했습니다."))
			.andExpect(jsonPath("$.data.paidAt").isEmpty())
			.andExpect(jsonPath("$.data.receiptUrl").isEmpty());
		payment(company, pending).andExpect(jsonPath("$.data.status").value("PENDING"));
	}

	@Test
	void 다른_회원의_결제와_없는_주문의_상세는_404() throws Exception {
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));

		payment(otherCompany, orderNo)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("ORDER_NOT_FOUND"));
		payment(company, "PH-20990101-000001").andExpect(status().isNotFound());
	}

	@Test
	void 확인_필요_주문의_상세를_조회하면_토스에_다시_확인해_최신_상태를_준다() throws Exception {
		String orderNo = unconfirmedOrder();
		given(tossPaymentsClient.findPaymentByOrderId(orderNo)).willReturn(Optional.of(donePayment(orderNo, 29000L)));

		payment(company, orderNo)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("PAID"))
			.andExpect(jsonPath("$.data.receiptUrl").value(RECEIPT_URL));
		assertThat(subscriptionRepository.count()).isEqualTo(1);

		// 다시 조회해도 이용권이 또 생기지 않는다
		payment(company, orderNo).andExpect(jsonPath("$.data.status").value("PAID"));
		assertThat(subscriptionRepository.count()).isEqualTo(1);
	}

	@Test
	void 확인_필요_주문을_다시_확인하지_못하면_상세는_확인_필요_그대로다() throws Exception {
		String orderNo = unconfirmedOrder();
		given(tossPaymentsClient.findPaymentByOrderId(orderNo))
			.willThrow(TossPaymentsException.noResponse("결제사 응답이 없습니다.", null));

		payment(company, orderNo)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("UNCONFIRMED"));
	}

	@Test
	void 테스트_코드_헤더는_설정이_켜진_서버에서만_토스_결제_승인에_넘긴다() throws Exception {
		String enabled = orderNo(order(company, BASIC, "MONTHLY", true));
		confirm(company, enabled, "REJECT_CARD_PAYMENT").andExpect(status().isOk()); // 테스트는 local 프로필이라 켜져 있다
		verify(tossPaymentsClient).approveBilling(anyString(), anyString(), anyLong(), eq(enabled), anyString(),
			eq("REJECT_CARD_PAYMENT"));

		Object target = AopTestUtils.getTargetObject(subscriptionService);
		ReflectionTestUtils.setField(target, "testCodeEnabled", false);
		try {
			String disabled = orderNo(order(otherCompany, BASIC, "MONTHLY", true));
			confirm(otherCompany, disabled, "REJECT_CARD_PAYMENT").andExpect(status().isOk());
			verify(tossPaymentsClient).approveBilling(anyString(), anyString(), anyLong(), eq(disabled), anyString(),
				isNull());
		} finally {
			ReflectionTestUtils.setField(target, "testCodeEnabled", true);
		}
	}

	@Test
	void 브라우저는_결제_승인에_테스트_코드_헤더를_보낼_수_있다() throws Exception {
		mockMvc.perform(options("/api/v1/subscriptions/confirm")
				.header(HttpHeaders.ORIGIN, "http://localhost:3000")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type,tosspayments-test-code"))
			.andExpect(status().isOk())
			.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
				containsStringIgnoringCase("TossPayments-Test-Code")));
	}

	@Test
	void 결제_요청_후_30분이_지난_주문은_승인하지_않는다() throws Exception {
		String expired = orderNo(order(company, BASIC, "MONTHLY", true));
		orderedAt(expired, LocalDateTime.now().minusMinutes(31));

		confirm(company, expired)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("ORDER_EXPIRED"));

		assertThat(findPayment(expired).getStatus()).isEqualTo(PaymentStatus.PENDING); // 결제 내역에 보이지 않게 그대로 둔다
		verify(tossPaymentsClient, never()).issueBillingKey(anyString(), anyString());

		String valid = orderNo(order(company, BASIC, "MONTHLY", true));
		orderedAt(valid, LocalDateTime.now().minusMinutes(29));
		confirm(company, valid).andExpect(status().isOk());
	}

	@Test
	void authKey가_없으면_결제_승인이_400() throws Exception {
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));

		mockMvc.perform(post("/api/v1/subscriptions/confirm")
				.header(HttpHeaders.AUTHORIZATION, bearer(company))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"orderNo":"%s"}
					""".formatted(orderNo)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
		verify(tossPaymentsClient, never()).issueBillingKey(any(), any());
	}

	@Test
	void 파트너_상담을_신청하면_201과_ID를_반환한다() throws Exception {
		mockMvc.perform(post("/api/v1/partner-consultations")
				.header(HttpHeaders.AUTHORIZATION, bearer(company))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"companyName":"팩허브포장","managerName":"홍길동","phone":"010-1234-5678",
					 "email":"contact@example.com","content":"맞춤 견적 상담 원합니다.","privacyAgreed":true}
					"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.partnerConsultationId").isNumber());
	}

	@Test
	void 파트너_상담은_개인정보_동의와_이메일_형식이_필요하다() throws Exception {
		mockMvc.perform(post("/api/v1/partner-consultations")
				.header(HttpHeaders.AUTHORIZATION, bearer(company))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"companyName":"팩허브포장","managerName":"홍길동","phone":"010-1234-5678",
					 "email":"not-an-email","content":"상담","privacyAgreed":false}
					"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors.length()").value(2));
	}

	@Test
	void 플랜_목록은_토큰이_없으면_401() throws Exception {
		mockMvc.perform(get("/api/v1/plans"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 일반회원은_결제를_요청할_수_없다() throws Exception {
		order(general, BASIC, "MONTHLY", true)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("COMPANY_MEMBER_REQUIRED"));
	}

	@Test
	void 일반회원은_결제를_승인할_수_없다() throws Exception {
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));

		confirm(general, orderNo)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("COMPANY_MEMBER_REQUIRED"));
	}

	@Test
	void 사업자_인증을_하지_않은_기업회원은_결제를_요청할_수_없다() throws Exception {
		Long unverified = saveUnverifiedMember("sub-unverified@test.com", "010-9000-0004", MemberType.COMPANY);

		order(unverified, BASIC, "MONTHLY", true)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("BUSINESS_NOT_VERIFIED"));
		assertThat(paymentRepository.count()).isZero();
	}

	@Test
	void 사업자_인증을_하지_않은_기업회원은_결제를_승인할_수_없다() throws Exception {
		Long unverified = saveUnverifiedMember("sub-unverified@test.com", "010-9000-0004", MemberType.COMPANY);

		confirm(unverified, "PH-20260101-000001")
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("BUSINESS_NOT_VERIFIED"));
	}

	@Test
	void 일반회원은_파트너_상담을_신청할_수_없다() throws Exception {
		mockMvc.perform(post("/api/v1/partner-consultations")
				.header(HttpHeaders.AUTHORIZATION, bearer(general))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"companyName":"팩허브포장","managerName":"홍길동","phone":"010-1234-5678",
					 "email":"contact@example.com","content":"맞춤 견적 상담 원합니다.","privacyAgreed":true}
					"""))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("COMPANY_MEMBER_REQUIRED"));
	}

	@Test
	void 이용_기간이_끝난_이용권은_이용_중으로_보지_않아_다시_결제할_수_있다() throws Exception {
		saveExpiredSubscription(company);

		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true).andExpect(status().isOk()));
		confirm(company, orderNo).andExpect(status().isOk());
	}

	@Test
	void 이용_기간이_끝난_이용권은_현재_이용권_조회에_나오지_않는다() throws Exception {
		saveExpiredSubscription(company);

		mockMvc.perform(get("/api/v1/subscriptions/me").header(HttpHeaders.AUTHORIZATION, bearer(company)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data").doesNotExist());
	}

	@Test
	void 결제일이_되면_저장된_카드로_정기결제하고_이용기간을_늘린다() throws Exception {
		LocalDate today = LocalDate.now();
		Long subscriptionId = paidSubscription();
		dueOn(subscriptionId, today);

		runRenewal();

		Subscription renewed = findSubscription(subscriptionId);
		assertThat(renewed.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
		assertThat(renewed.getCurrentPeriodStart()).isEqualTo(today);
		assertThat(renewed.getCurrentPeriodEnd()).isEqualTo(BillingCycle.MONTHLY.periodEnd(today));
		assertThat(renewed.getNextBillingDate()).isEqualTo(renewed.getCurrentPeriodEnd().plusDays(1));
		List<Payment> orders = renewalOrders(subscriptionId);
		assertThat(orders).hasSize(1);
		Payment order = orders.get(0);
		assertThat(order.getStatus()).isEqualTo(PaymentStatus.PAID);
		assertThat(order.getAmount()).isEqualTo(29000L);
		assertThat(order.getPeriodStart()).isEqualTo(today);
		assertThat(order.getPeriodEnd()).isEqualTo(renewed.getCurrentPeriodEnd());
		assertThat(order.getMethodSummary()).isEqualTo("현대카드 · 123*");
		assertThat(order.getPaidAt()).isNotNull();
		verify(tossPaymentsClient).approveBilling(eq(BILLING_KEY), anyString(), eq(29000L), eq(order.getOrderNo()),
			eq("PackHub Basic 월간 이용권"), isNull());

		runRenewal(); // 같은 날 다시 돌아도 다시 결제하지 않는다
		verifyApprovals(2); // 첫 결제 + 정기결제
	}

	@Test
	void 플랜_변경_예약이_있으면_정기결제_때_새_플랜_가격으로_결제하고_플랜을_바꾼다() throws Exception {
		Long subscriptionId = paidSubscription();
		changePlan(company, BOOST).andExpect(status().isOk());
		dueOn(subscriptionId, LocalDate.now());

		runRenewal();

		Subscription renewed = findSubscription(subscriptionId);
		assertThat(renewed.getPlanId()).isEqualTo(BOOST);
		assertThat(renewed.getPendingPlanId()).isNull();
		Payment order = renewalOrders(subscriptionId).get(0);
		assertThat(order.getAmount()).isEqualTo(79000L);
		assertThat(order.getPlanNameSnapshot()).isEqualTo("PackHub Boost");
		assertThat(order.getStatus()).isEqualTo(PaymentStatus.PAID);
	}

	@Test
	void 정기결제가_거절되면_요금_미납으로_계속_이용하고_다음_날_다시_시도한다() throws Exception {
		LocalDate today = LocalDate.now();
		Long subscriptionId = paidSubscription();
		dueOn(subscriptionId, today.minusDays(1));
		rejectApproval();

		runRenewal();

		Payment failed = renewalOrders(subscriptionId).get(0);
		assertThat(failed.getStatus()).isEqualTo(PaymentStatus.FAILED);
		assertThat(failed.getFailureReason()).isEqualTo("한도초과 혹은 잔액부족으로 결제에 실패했습니다.");
		assertThat(findSubscription(subscriptionId).getStatus()).isEqualTo(SubscriptionStatus.PAYMENT_FAILED);
		assertThat(subscriptionService.hasSubscriptionInUse(company)).isTrue(); // 재시도 기간에도 이용한다
		verify(tossPaymentsClient, never()).deleteBillingKey(anyString());      // 다음 시도에 쓸 카드
		mockMvc.perform(get("/api/v1/subscriptions/me").header(HttpHeaders.AUTHORIZATION, bearer(company)))
			.andExpect(jsonPath("$.data.status").value("PAYMENT_FAILED"));

		runRenewal(); // 같은 날에는 다시 시도하지 않는다
		verifyApprovals(2);

		orderedAt(failed.getOrderNo(), today.minusDays(1).atTime(10, 0)); // 하루가 지났다
		willAnswer(invocation -> donePayment(invocation.getArgument(3), invocation.getArgument(2)))
			.given(tossPaymentsClient).approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any());
		runRenewal();

		Subscription renewed = findSubscription(subscriptionId);
		assertThat(renewed.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
		assertThat(renewed.getCurrentPeriodStart()).isEqualTo(today.minusDays(1)); // 이용기간은 원래 결제일부터
		assertThat(renewalOrders(subscriptionId)).extracting(Payment::getStatus)
			.containsExactly(PaymentStatus.FAILED, PaymentStatus.PAID);
	}

	@Test
	void 정기결제가_네_번_모두_실패하면_만료하고_카드를_지운다() throws Exception {
		LocalDate due = LocalDate.now().minusDays(3);
		Long subscriptionId = paidSubscription();
		dueOn(subscriptionId, due);
		rejectApproval();

		for (int day = 0; day < 4; day++) {
			runRenewal();
			Payment latest = renewalOrders(subscriptionId).get(day);
			orderedAt(latest.getOrderNo(), due.plusDays(day).atTime(10, 0)); // 하루 간격으로 시도한 것처럼
			if (day < 3) {
				assertThat(findSubscription(subscriptionId).getStatus()).isEqualTo(SubscriptionStatus.PAYMENT_FAILED);
			}
		}

		Subscription expired = findSubscription(subscriptionId);
		assertThat(expired.getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
		assertThat(expired.isAutoRenew()).isFalse();
		assertThat(expired.getNextBillingDate()).isNull();
		assertThat(renewalOrders(subscriptionId)).hasSize(4)
			.allMatch(payment -> payment.getStatus() == PaymentStatus.FAILED);
		assertThat(subscriptionService.hasSubscriptionInUse(company)).isFalse();
		verify(tossPaymentsClient).deleteBillingKey(BILLING_KEY);
		assertThat(paymentMethodRepository.findAll()).allMatch(PaymentMethod::isDeleted);

		runRenewal(); // 만료한 뒤에는 더 시도하지 않는다
		verifyApprovals(1 + 4);
	}

	@Test
	void 정기결제_결과를_모르면_확인_필요로_남기고_결제_확인에서_이용기간을_늘린다() throws Exception {
		LocalDate today = LocalDate.now();
		Long subscriptionId = paidSubscription();
		dueOn(subscriptionId, today);
		willThrow(TossPaymentsException.unknown("FAILED_INTERNAL_SYSTEM_PROCESSING", "잠시 후 다시 시도해주세요.", 500))
			.given(tossPaymentsClient).approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any());
		given(tossPaymentsClient.findPaymentByOrderId(anyString())).willReturn(Optional.empty());

		runRenewal();

		Payment unconfirmed = renewalOrders(subscriptionId).get(0);
		assertThat(unconfirmed.getStatus()).isEqualTo(PaymentStatus.UNCONFIRMED);
		assertThat(findSubscription(subscriptionId).getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
		assertThat(subscriptionService.hasSubscriptionInUse(company)).isTrue();

		given(tossPaymentsClient.findPaymentByOrderId(unconfirmed.getOrderNo()))
			.willReturn(Optional.of(donePayment(unconfirmed.getOrderNo(), 29000L)));
		subscriptionService.reconcile(unconfirmed.getOrderNo());

		assertThat(subscriptionRepository.count()).isEqualTo(1); // 새 이용권을 만들지 않고 기존 이용권을 늘린다
		Subscription renewed = findSubscription(subscriptionId);
		assertThat(renewed.getCurrentPeriodStart()).isEqualTo(today);
		assertThat(renewed.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
		assertThat(findPayment(unconfirmed.getOrderNo()).getStatus()).isEqualTo(PaymentStatus.PAID);
	}

	@Test
	void 확인_필요였던_정기결제가_결제_안_됨으로_확인되면_카드를_남기고_재시도한다() throws Exception {
		Long subscriptionId = paidSubscription();
		dueOn(subscriptionId, LocalDate.now());
		willThrow(TossPaymentsException.noResponse("결제사 응답이 없습니다.", null))
			.given(tossPaymentsClient).approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any());
		given(tossPaymentsClient.findPaymentByOrderId(anyString())).willReturn(Optional.empty());
		runRenewal();
		String orderNo = renewalOrders(subscriptionId).get(0).getOrderNo();

		given(tossPaymentsClient.findPaymentByOrderId(orderNo))
			.willReturn(Optional.of(tossPayment(orderNo, "ABORTED", 29000L)));
		subscriptionService.reconcile(orderNo);

		assertThat(findPayment(orderNo).getStatus()).isEqualTo(PaymentStatus.FAILED);
		assertThat(findSubscription(subscriptionId).getStatus()).isEqualTo(SubscriptionStatus.PAYMENT_FAILED);
		verify(tossPaymentsClient, never()).deleteBillingKey(anyString());
		assertThat(paymentMethodRepository.findAll()).noneMatch(PaymentMethod::isDeleted);
	}

	@Test
	void 정기결제_도중_오류가_나도_주문이_확인_필요로_남아_이중_결제하지_않는다() throws Exception {
		Long subscriptionId = paidSubscription();
		dueOn(subscriptionId, LocalDate.now());
		willThrow(new IllegalStateException("결제 도중 서버 오류"))
			.given(tossPaymentsClient).approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any());

		runRenewal(); // 스케줄러는 오류를 로그로 남기고 넘어간다

		Payment order = renewalOrders(subscriptionId).get(0);
		assertThat(order.getStatus()).isEqualTo(PaymentStatus.UNCONFIRMED); // 결제 전에 커밋해 둔 주문
		orderedAt(order.getOrderNo(), LocalDateTime.now().minusDays(1));     // 다음 날이 되어도
		runRenewal();
		verifyApprovals(2); // 확인 필요 주문이 있으면 새로 결제하지 않는다
		assertThat(renewalOrders(subscriptionId)).hasSize(1);
	}

	@Test
	void 해지_예약한_이용권은_종료일_다음_날_만료하고_카드를_지운다() throws Exception {
		Long subscriptionId = paidSubscription();
		cancellation(company, true).andExpect(status().isOk());
		jdbcTemplate.update("UPDATE Subscription SET currentPeriodEnd = ? WHERE subscriptionId = ?",
			LocalDate.now(), subscriptionId);

		runRenewal(); // 종료일 당일에는 그대로
		assertThat(findSubscription(subscriptionId).getStatus()).isEqualTo(SubscriptionStatus.CANCEL_SCHEDULED);

		jdbcTemplate.update("UPDATE Subscription SET currentPeriodEnd = ? WHERE subscriptionId = ?",
			LocalDate.now().minusDays(1), subscriptionId);
		assertThat(subscriptionService.hasSubscriptionInUse(company)).isFalse(); // 스케줄러 전에도 이용은 끝났다
		runRenewal();

		assertThat(findSubscription(subscriptionId).getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
		verify(tossPaymentsClient).deleteBillingKey(BILLING_KEY);
		verifyApprovals(1); // 결제하지 않는다
	}

	@Test
	void 결제일_전이면_결제하지_않고_결제일_당일에는_결제_전에도_이용_중이다() throws Exception {
		Long subscriptionId = paidSubscription();
		dueOn(subscriptionId, LocalDate.now().plusDays(1));
		runRenewal();
		verifyApprovals(1);

		dueOn(subscriptionId, LocalDate.now()); // 종료일이 어제지만 아직 결제 전
		assertThat(subscriptionService.hasSubscriptionInUse(company)).isTrue();
	}

	@Test
	void 카드가_없는_이용권은_결제일에_결제하지_않고_만료한다() throws Exception {
		Long subscriptionId = subscriptionRepository.save(
			Subscription.startPaid(company, BASIC, BillingCycle.MONTHLY, LocalDate.now(), null)).getSubscriptionId();
		dueOn(subscriptionId, LocalDate.now());

		runRenewal();

		assertThat(findSubscription(subscriptionId).getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
		verifyApprovals(0);
	}

	@Test
	void 플랜을_바꾸면_다음_결제일부터_새_플랜으로_예약된다() throws Exception {
		confirm(company, orderNo(order(company, BASIC, "MONTHLY", true))).andExpect(status().isOk());

		changePlan(company, BOOST)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.plan.code").value("BASIC"))       // 지금 이용기간은 그대로
			.andExpect(jsonPath("$.data.price").value(29000))
			.andExpect(jsonPath("$.data.pendingPlan.code").value("BOOST"))
			.andExpect(jsonPath("$.data.nextBillingAmount").value(79000));

		Subscription subscription = subscriptionRepository.findAll().get(0);
		assertThat(subscription.getPlanId()).isEqualTo(BASIC);
		assertThat(subscription.getPendingPlanId()).isEqualTo(BOOST);
		verify(tossPaymentsClient, times(1)).approveBilling(anyString(), anyString(), anyLong(), anyString(),
			anyString(), any()); // 첫 결제만. 차액은 받지 않는다
		mockMvc.perform(get("/api/v1/subscriptions/me").header(HttpHeaders.AUTHORIZATION, bearer(company)))
			.andExpect(jsonPath("$.data.pendingPlan.code").value("BOOST"));
	}

	@Test
	void 현재_플랜을_보내면_플랜_변경_예약이_취소된다() throws Exception {
		confirm(company, orderNo(order(company, BASIC, "MONTHLY", true))).andExpect(status().isOk());
		changePlan(company, BOOST).andExpect(status().isOk());
		changePlan(company, BOOST).andExpect(status().isOk())             // 여러 번 보내도 같다
			.andExpect(jsonPath("$.data.pendingPlan.code").value("BOOST"));

		changePlan(company, BASIC)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.pendingPlan").doesNotExist())
			.andExpect(jsonPath("$.data.nextBillingAmount").value(29000));

		assertThat(subscriptionRepository.findAll().get(0).getPendingPlanId()).isNull();
	}

	@Test
	void 해지_예약하면_플랜_변경_예약이_지워지고_해지_예약_중에는_플랜을_바꿀_수_없다() throws Exception {
		confirm(company, orderNo(order(company, BASIC, "MONTHLY", true))).andExpect(status().isOk());
		changePlan(company, BOOST).andExpect(status().isOk());

		cancellation(company, true)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.pendingPlan").doesNotExist());
		changePlan(company, BOOST)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("SUBSCRIPTION_CANCEL_SCHEDULED"));

		cancellation(company, false)                                     // 예약 취소해도 플랜 변경은 되살리지 않는다
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.pendingPlan").doesNotExist());
	}

	@Test
	void 바꿀_수_없는_플랜이나_이용권이_없으면_플랜_변경이_실패한다() throws Exception {
		changePlan(company, BOOST)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("SUBSCRIPTION_NOT_FOUND"));
		changePlan(general, BOOST)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("COMPANY_MEMBER_REQUIRED"));

		confirm(company, orderNo(order(company, BASIC, "MONTHLY", true))).andExpect(status().isOk());
		changePlan(company, PARTNER)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("CONSULT_ONLY_PLAN"));
		changePlan(company, 999L)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("PLAN_NOT_FOUND"));
		assertThat(subscriptionRepository.findAll().get(0).getPendingPlanId()).isNull();
	}

	@Test
	void 해지_예약하면_자동결제가_꺼지고_종료일까지는_계속_이용한다() throws Exception {
		LocalDate today = LocalDate.now();
		confirm(company, orderNo(order(company, BASIC, "MONTHLY", true))).andExpect(status().isOk());
		String end = today.plusMonths(1).minusDays(1).toString();

		cancellation(company, true)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("CANCEL_SCHEDULED"))
			.andExpect(jsonPath("$.data.autoRenew").value(false))
			.andExpect(jsonPath("$.data.nextBillingDate").doesNotExist())
			.andExpect(jsonPath("$.data.nextBillingAmount").doesNotExist())
			.andExpect(jsonPath("$.data.currentPeriodEnd").value(end));

		Subscription subscription = subscriptionRepository.findAll().get(0);
		assertThat(subscription.getCancelRequestedAt()).isNotNull();
		assertThat(subscription.getPaymentMethodId()).isNotNull(); // 예약 취소에 대비해 카드는 남긴다
		verify(tossPaymentsClient, never()).deleteBillingKey(anyString());
		assertThat(subscriptionService.hasSubscriptionInUse(company)).isTrue(); // 종료일까지 이용
		order(company, BASIC, "MONTHLY", true)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("SUBSCRIPTION_ALREADY_ACTIVE"));
		mockMvc.perform(get("/api/v1/subscriptions/me").header(HttpHeaders.AUTHORIZATION, bearer(company)))
			.andExpect(jsonPath("$.data.status").value("CANCEL_SCHEDULED"));
	}

	@Test
	void 해지_예약을_취소하면_자동결제가_다시_켜진다() throws Exception {
		LocalDate today = LocalDate.now();
		confirm(company, orderNo(order(company, BASIC, "MONTHLY", true))).andExpect(status().isOk());
		cancellation(company, true).andExpect(status().isOk());

		cancellation(company, false)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("ACTIVE"))
			.andExpect(jsonPath("$.data.autoRenew").value(true))
			.andExpect(jsonPath("$.data.nextBillingDate").value(today.plusMonths(1).toString()))
			.andExpect(jsonPath("$.data.nextBillingAmount").value(29000));

		assertThat(subscriptionRepository.findAll().get(0).getCancelRequestedAt()).isNull();
	}

	@Test
	void 해지_예약과_예약_취소는_여러_번_보내도_결과가_같다() throws Exception {
		confirm(company, orderNo(order(company, BASIC, "MONTHLY", true))).andExpect(status().isOk());
		cancellation(company, false).andExpect(status().isOk())              // 해지 예약 전 취소: 그대로 ACTIVE
			.andExpect(jsonPath("$.data.status").value("ACTIVE"));
		cancellation(company, true).andExpect(status().isOk());
		LocalDateTime requestedAt = subscriptionRepository.findAll().get(0).getCancelRequestedAt();

		cancellation(company, true).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("CANCEL_SCHEDULED"));

		assertThat(subscriptionRepository.findAll().get(0).getCancelRequestedAt()).isEqualTo(requestedAt);
	}

	@Test
	void 이용기간이_끝난_뒤에는_해지_예약을_취소할_수_없다() throws Exception {
		confirm(company, orderNo(order(company, BASIC, "MONTHLY", true))).andExpect(status().isOk());
		cancellation(company, true).andExpect(status().isOk());
		jdbcTemplate.update("UPDATE Subscription SET currentPeriodEnd = ? WHERE memberId = ?",
			LocalDate.now().minusDays(1), company);

		cancellation(company, false)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("SUBSCRIPTION_NOT_FOUND"));
	}

	@Test
	void 이용권이_없거나_일반회원이면_해지할_수_없다() throws Exception {
		cancellation(company, true)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("SUBSCRIPTION_NOT_FOUND"));
		cancellation(general, true)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("COMPANY_MEMBER_REQUIRED"));
	}

	@Test
	void 결제수단을_바꾸면_다음_정기결제부터_새_카드를_쓰고_예전_카드는_지운다() throws Exception {
		String customerKey = customerKey(order(company, BASIC, "MONTHLY", true));
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));
		confirm(company, orderNo).andExpect(status().isOk());
		Long oldMethodId = findPayment(orderNo).getPaymentMethodId();
		givenNewCard(customerKey);

		changePaymentMethod(company, NEW_AUTH_KEY)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.cardBrand").value("신한카드"))
			.andExpect(jsonPath("$.data.cardLast4").value("456*"));

		verify(tossPaymentsClient).issueBillingKey(NEW_AUTH_KEY, customerKey);
		verify(tossPaymentsClient).deleteBillingKey(BILLING_KEY);
		verify(tossPaymentsClient, times(1)).approveBilling(anyString(), anyString(), anyLong(), anyString(),
			anyString(), any()); // 첫 결제만. 카드 변경은 결제하지 않는다
		Subscription subscription = subscriptionRepository.findAll().get(0);
		PaymentMethod newMethod = paymentMethodRepository.findById(subscription.getPaymentMethodId()).orElseThrow();
		assertThat(newMethod.getPaymentMethodId()).isNotEqualTo(oldMethodId);
		assertThat(billingKeyEncryptor.decrypt(newMethod.getPgBillingKey())).isEqualTo(NEW_BILLING_KEY);
		assertThat(newMethod.isPrimary()).isTrue();
		PaymentMethod oldMethod = paymentMethodRepository.findById(oldMethodId).orElseThrow();
		assertThat(oldMethod.getDeletedAt()).isNotNull();
		assertThat(oldMethod.isPrimary()).isFalse();
		assertThat(findPayment(orderNo).getMethodSummary()).isEqualTo("현대카드 · 123*"); // 지난 결제 기록은 그대로

		mockMvc.perform(get("/api/v1/subscriptions/me").header(HttpHeaders.AUTHORIZATION, bearer(company)))
			.andExpect(jsonPath("$.data.paymentMethod.cardBrand").value("신한카드"))
			.andExpect(jsonPath("$.data.customerKey").value(customerKey));
	}

	@Test
	void 결제수단을_동시에_두_번_바꿔도_쓰지_않는_카드가_남지_않는다() throws Exception {
		String customerKey = customerKey(order(company, BASIC, "MONTHLY", true));
		confirm(company, orderNo(order(company, BASIC, "MONTHLY", true))).andExpect(status().isOk());
		// 빌링키 발급이 0.5초 걸리게 해서 두 요청이 겹치게 만든다. authKey마다 다른 빌링키를 준다
		given(tossPaymentsClient.issueBillingKey(anyString(), eq(customerKey))).willAnswer(invocation -> {
			Thread.sleep(500);
			return new TossBilling(customerKey, "billing-" + invocation.getArgument(0), SHINHAN_CHECK);
		});

		CompletableFuture<Integer> first = CompletableFuture.supplyAsync(() -> changeStatus(company, "auth-1"));
		CompletableFuture<Integer> second = CompletableFuture.supplyAsync(() -> changeStatus(company, "auth-2"));
		assertThat(List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
			.containsExactly(200, 200);

		List<PaymentMethod> alive = paymentMethodRepository.findAll().stream()
			.filter(method -> method.getDeletedAt() == null)
			.toList();
		assertThat(alive).hasSize(1);
		assertThat(alive.get(0).getPaymentMethodId())
			.isEqualTo(subscriptionRepository.findAll().get(0).getPaymentMethodId());
		verify(tossPaymentsClient).deleteBillingKey(BILLING_KEY);
		verify(tossPaymentsClient, times(2)).deleteBillingKey(anyString()); // 첫 카드 + 먼저 바꾼 카드
	}

	@Test
	void 토스가_카드_등록을_거절하면_400이고_기존_카드는_그대로다() throws Exception {
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));
		confirm(company, orderNo).andExpect(status().isOk());
		Long oldMethodId = findPayment(orderNo).getPaymentMethodId();
		willThrow(TossPaymentsException.rejected("INVALID_CARD_EXPIRATION", "카드 유효기간을 다시 확인해주세요.", 400))
			.given(tossPaymentsClient).issueBillingKey(eq(NEW_AUTH_KEY), anyString());

		changePaymentMethod(company, NEW_AUTH_KEY)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("CARD_REGISTRATION_FAILED"))
			.andExpect(jsonPath("$.error.message").value("카드 유효기간을 다시 확인해주세요."));

		assertThat(subscriptionRepository.findAll().get(0).getPaymentMethodId()).isEqualTo(oldMethodId);
		assertThat(paymentMethodRepository.findById(oldMethodId).orElseThrow().getDeletedAt()).isNull();
		assertThat(paymentMethodRepository.count()).isEqualTo(1);
		verify(tossPaymentsClient, never()).deleteBillingKey(anyString());
	}

	@Test
	void 예전_빌링키를_지우지_못해도_결제수단_변경은_성공한다() throws Exception {
		String customerKey = customerKey(order(company, BASIC, "MONTHLY", true));
		confirm(company, orderNo(order(company, BASIC, "MONTHLY", true))).andExpect(status().isOk());
		givenNewCard(customerKey);
		willThrow(TossPaymentsException.noResponse("결제사 응답이 없습니다.", null))
			.given(tossPaymentsClient).deleteBillingKey(BILLING_KEY);

		changePaymentMethod(company, NEW_AUTH_KEY).andExpect(status().isOk());

		PaymentMethod newMethod = paymentMethodRepository.findById(
			subscriptionRepository.findAll().get(0).getPaymentMethodId()).orElseThrow();
		assertThat(newMethod.getCardBrand()).isEqualTo("신한카드");
	}

	@Test
	void 예전_빌링키는_카드_변경이_커밋된_뒤에_지운다() throws Exception {
		String customerKey = customerKey(order(company, BASIC, "MONTHLY", true));
		confirm(company, orderNo(order(company, BASIC, "MONTHLY", true))).andExpect(status().isOk());
		givenNewCard(customerKey);
		// 토스에서 지우는 순간 DB에 커밋된 카드를 본다. 요청 스레드의 트랜잭션을 피하려고 다른 스레드에서 읽는다
		AtomicReference<Long> committedMethodId = new AtomicReference<>();
		willAnswer(invocation -> {
			committedMethodId.set(CompletableFuture.supplyAsync(() -> jdbcTemplate.queryForObject(
				"SELECT paymentMethodId FROM Subscription", Long.class)).get(10, TimeUnit.SECONDS));
			return null;
		}).given(tossPaymentsClient).deleteBillingKey(BILLING_KEY);

		changePaymentMethod(company, NEW_AUTH_KEY).andExpect(status().isOk());

		assertThat(committedMethodId.get()).isEqualTo(subscriptionRepository.findAll().get(0).getPaymentMethodId());
	}

	@Test
	void 카드_변경이_롤백되면_새_빌링키를_지우고_예전_카드는_그대로다() throws Exception {
		String customerKey = customerKey(order(company, BASIC, "MONTHLY", true));
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));
		confirm(company, orderNo).andExpect(status().isOk());
		Long oldMethodId = findPayment(orderNo).getPaymentMethodId();
		givenNewCard(customerKey);
		willThrow(new IllegalStateException("예상 밖 오류")).given(billingKeyEncryptor).decrypt(anyString());

		changePaymentMethod(company, NEW_AUTH_KEY).andExpect(status().isInternalServerError());

		verify(tossPaymentsClient).deleteBillingKey(NEW_BILLING_KEY);
		verify(tossPaymentsClient, never()).deleteBillingKey(BILLING_KEY);
		assertThat(subscriptionRepository.findAll().get(0).getPaymentMethodId()).isEqualTo(oldMethodId);
		assertThat(paymentMethodRepository.findById(oldMethodId).orElseThrow().getDeletedAt()).isNull();
		assertThat(paymentMethodRepository.count()).isEqualTo(1);
	}

	@Test
	void 정기결제_결과를_확인하는_동안에는_해지_플랜_변경_카드_변경을_할_수_없다() throws Exception {
		Long subscriptionId = paidSubscription();
		givenNewCard(memberRepository.findCustomerKey(company).orElseThrow());
		dueOn(subscriptionId, LocalDate.now());
		willThrow(TossPaymentsException.noResponse("결제사 응답이 없습니다.", null))
			.given(tossPaymentsClient).approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any());
		given(tossPaymentsClient.findPaymentByOrderId(anyString())).willReturn(Optional.empty());
		runRenewal();
		String orderNo = renewalOrders(subscriptionId).get(0).getOrderNo();

		for (ResultActions result : List.of(cancellation(company, true), changePlan(company, BOOST),
			changePaymentMethod(company, NEW_AUTH_KEY))) {
			result.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error.code").value("PAYMENT_RESULT_PENDING"));
		}
		Subscription unchanged = findSubscription(subscriptionId);
		assertThat(unchanged.isAutoRenew()).isTrue();
		assertThat(unchanged.getPendingPlanId()).isNull();
		verify(tossPaymentsClient, never()).issueBillingKey(eq(NEW_AUTH_KEY), anyString());

		given(tossPaymentsClient.findPaymentByOrderId(orderNo))
			.willReturn(Optional.of(donePayment(orderNo, 29000L)));
		subscriptionService.reconcile(orderNo);
		cancellation(company, true).andExpect(status().isOk()); // 결과가 정해지면 다시 할 수 있다
	}

	@Test
	void 마이그레이션은_종료일이_지난_ACTIVE_이용권만_만료해_정기결제_대상에서_뺀다() throws Exception {
		Long ended = subscriptionRepository.save(Subscription.startPaid(company, BASIC, BillingCycle.MONTHLY,
			LocalDate.now().minusMonths(2), null)).getSubscriptionId(); // 11-10 전에 끝나 ACTIVE로 남은 이용권
		Long current = subscriptionRepository.save(Subscription.startPaid(otherCompany, BASIC, BillingCycle.MONTHLY,
			LocalDate.now(), null)).getSubscriptionId();
		assertThat(subscriptionService.findSubscriptionIdsDueForRenewal()).containsExactly(ended);

		jdbcTemplate.execute(new ClassPathResource("db/migration/V20261218_2000__expire_ended_subscriptions.sql")
			.getContentAsString(StandardCharsets.UTF_8));

		Subscription expired = findSubscription(ended);
		assertThat(expired.getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
		assertThat(expired.isAutoRenew()).isFalse();
		assertThat(expired.getNextBillingDate()).isNull();
		assertThat(findSubscription(current).getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
		assertThat(subscriptionService.findSubscriptionIdsDueForRenewal()).isEmpty();
		assertThat(subscriptionService.hasSubscriptionInUse(company)).isFalse();
	}

	@Test
	void 회원_탈퇴는_이용권을_바로_만료하고_카드를_지워_정기결제하지_않는다() throws Exception {
		Long subscriptionId = paidSubscription();

		subscriptionService.cancelForWithdrawal(company);

		Subscription expired = findSubscription(subscriptionId);
		assertThat(expired.getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
		assertThat(expired.isAutoRenew()).isFalse();
		assertThat(expired.getNextBillingDate()).isNull();
		assertThat(paymentMethodRepository.findAll()).allMatch(PaymentMethod::isDeleted);
		verify(tossPaymentsClient).deleteBillingKey(BILLING_KEY);
		assertThat(subscriptionService.hasSubscriptionInUse(company)).isFalse();

		dueOn(subscriptionId, LocalDate.now());
		runRenewal();
		verifyApprovals(1); // 첫 결제뿐
	}

	@Test
	void 요금_미납_중에_탈퇴하면_남은_재시도를_하지_않는다() throws Exception {
		Long subscriptionId = paidSubscription();
		dueOn(subscriptionId, LocalDate.now().minusDays(1));
		rejectApproval();
		runRenewal();
		assertThat(findSubscription(subscriptionId).getStatus()).isEqualTo(SubscriptionStatus.PAYMENT_FAILED);
		orderedAt(renewalOrders(subscriptionId).get(0).getOrderNo(), LocalDateTime.now().minusDays(1));

		subscriptionService.cancelForWithdrawal(company);
		runRenewal(); // 다음 날 재시도 차례

		assertThat(findSubscription(subscriptionId).getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
		verifyApprovals(2); // 첫 결제 + 거절된 정기결제 한 번
	}

	@Test
	void 해지_예약_중에_탈퇴해도_바로_만료하고_이용권이_없으면_넘어간다() throws Exception {
		Long subscriptionId = paidSubscription();
		cancellation(company, true).andExpect(status().isOk());

		subscriptionService.cancelForWithdrawal(company);
		subscriptionService.cancelForWithdrawal(otherCompany);

		assertThat(findSubscription(subscriptionId).getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
		assertThat(paymentMethodRepository.findAll()).allMatch(PaymentMethod::isDeleted);
	}

	@Test
	void 결제_결과를_확인하는_중이면_탈퇴할_수_없다() throws Exception {
		String orderNo = unconfirmedOrder();

		assertThatThrownBy(() -> subscriptionService.cancelForWithdrawal(company))
			.isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_RESULT_PENDING));
		assertThat(paymentMethodRepository.findAll()).noneMatch(PaymentMethod::isDeleted);
		verify(tossPaymentsClient, never()).deleteBillingKey(anyString());
		assertThat(findPayment(orderNo).getStatus()).isEqualTo(PaymentStatus.UNCONFIRMED);
	}

	@Test
	void 탈퇴가_롤백되면_이용권과_빌링키는_그대로다() throws Exception {
		Long subscriptionId = paidSubscription();

		new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
			subscriptionService.cancelForWithdrawal(company);
			status.setRollbackOnly(); // 탈퇴 서비스의 다른 처리가 실패한 경우
		});

		assertThat(findSubscription(subscriptionId).getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
		assertThat(paymentMethodRepository.findAll()).noneMatch(PaymentMethod::isDeleted);
		verify(tossPaymentsClient, never()).deleteBillingKey(anyString());
	}

	@Test
	void 탈퇴한_회원은_결제를_요청하거나_승인할_수_없다() throws Exception {
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true)); // 탈퇴 전에 열어 둔 주문
		jdbcTemplate.update("UPDATE Member SET status = 'WITHDRAWN' WHERE memberId = ?", company);

		confirm(company, orderNo)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("MEMBER_WITHDRAWN"));
		order(company, BASIC, "MONTHLY", true)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("MEMBER_WITHDRAWN"));
		verify(tossPaymentsClient, never()).issueBillingKey(anyString(), anyString());
	}

	@Test
	void 이용_중인_이용권이_없으면_결제수단_변경이_404() throws Exception {
		saveExpiredSubscription(company);

		changePaymentMethod(company, NEW_AUTH_KEY)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("SUBSCRIPTION_NOT_FOUND"));
		verify(tossPaymentsClient, never()).issueBillingKey(anyString(), anyString());
	}

	@Test
	void 일반회원은_결제수단을_바꿀_수_없다() throws Exception {
		changePaymentMethod(general, NEW_AUTH_KEY)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("COMPANY_MEMBER_REQUIRED"));
	}

	@Test
	void authKey가_없으면_결제수단_변경이_400() throws Exception {
		changePaymentMethod(company, " ").andExpect(status().isBadRequest());
	}

	@Test
	void 일반회원의_현재_이용권_조회는_data가_없다() throws Exception {
		mockMvc.perform(get("/api/v1/subscriptions/me").header(HttpHeaders.AUTHORIZATION, bearer(general)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data").doesNotExist());
	}

	@Test
	void 토큰_속_회원이_없으면_401() throws Exception {
		order(999_999L, BASIC, "MONTHLY", true)
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	private ResultActions order(long memberId, long planId, String billingCycle, boolean agreed) throws Exception {
		return mockMvc.perform(post("/api/v1/subscriptions")
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
				{"planId":%d,"billingCycle":"%s","agreePaymentTerms":%b,"agreeRecurringPayment":%b}
				""".formatted(planId, billingCycle, agreed, agreed)));
	}

	private ResultActions confirm(long memberId, String orderNo) throws Exception {
		return confirm(memberId, orderNo, null);
	}

	/** testCode가 있으면 토스 에러 재현 헤더(TossPayments-Test-Code)를 붙인다 */
	private ResultActions confirm(long memberId, String orderNo, String testCode) throws Exception {
		return mockMvc.perform(post("/api/v1/subscriptions/confirm")
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId))
			.headers(testCode == null ? new HttpHeaders() : headersOf("TossPayments-Test-Code", testCode))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
				{"orderNo":"%s","authKey":"%s"}
				""".formatted(orderNo, AUTH_KEY)));
	}

	private static HttpHeaders headersOf(String name, String value) {
		HttpHeaders headers = new HttpHeaders();
		headers.set(name, value);
		return headers;
	}

	/** 다른 스레드에서 승인할 때 쓴다 (CompletableFuture 안에서는 checked 예외를 던질 수 없다) */
	private int confirmStatus(long memberId, String orderNo) {
		try {
			return confirm(memberId, orderNo).andReturn().getResponse().getStatus();
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	/** 토스가 승인을 거절해 실패(FAILED)한 주문을 만든다. 이후 승인은 다시 성공하게 되돌린다 */
	private String failedOrder() throws Exception {
		given(tossPaymentsClient.approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any()))
			.willThrow(TossPaymentsException.rejected("REJECT_CARD_PAYMENT", "한도초과 혹은 잔액부족으로 결제에 실패했습니다.",
				403));
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));
		confirm(company, orderNo).andExpect(status().isBadRequest());
		// 예외를 던지게 해 둔 메서드라 given(mock.메서드()) 형태로는 다시 설정할 수 없다
		willAnswer(invocation -> donePayment(invocation.getArgument(3), invocation.getArgument(2)))
			.given(tossPaymentsClient).approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any());
		return orderNo;
	}

	private ResultActions payments(long memberId, String query) throws Exception {
		return mockMvc.perform(get("/api/v1/subscriptions/payments" + query)
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId)));
	}

	private ResultActions payment(long memberId, String orderNo) throws Exception {
		return mockMvc.perform(get("/api/v1/subscriptions/payments/" + orderNo)
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId)));
	}

	/** 승인 결과를 모르고 조회해도 결제가 없어 확인 필요(UNCONFIRMED)로 남은 주문을 만든다 */
	private String unconfirmedOrder() throws Exception {
		given(tossPaymentsClient.approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any()))
			.willThrow(TossPaymentsException.noResponse("결제사 응답이 없습니다.", null));
		given(tossPaymentsClient.findPaymentByOrderId(anyString())).willReturn(Optional.empty());
		String orderNo = orderNo(order(company, BASIC, "MONTHLY", true));
		confirm(company, orderNo)
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("PAYMENT_RESULT_UNKNOWN"));
		return orderNo;
	}

	/** 주문 시각(createdAt)을 옮긴다. 결제 요청 후 시간이 지난 주문을 확인할 때 쓴다 */
	private void orderedAt(String orderNo, LocalDateTime time) {
		jdbcTemplate.update("UPDATE Payment SET createdAt = ? WHERE orderNo = ?", time, orderNo);
	}

	/** 확인 필요가 된 시각(updatedAt)을 옮긴다. 시간이 지난 뒤의 다시 조회를 확인할 때 쓴다 */
	private void unconfirmedSince(String orderNo, LocalDateTime time) {
		jdbcTemplate.update("UPDATE Payment SET updatedAt = ? WHERE orderNo = ?", time, orderNo);
	}

	private static TossPayment tossPayment(String orderId, String status, Long amount) {
		return new TossPayment(PAYMENT_KEY, orderId, status, amount, null, HYUNDAI_CREDIT, null);
	}

	/** 토스 결제 승인 성공 응답 (자동결제 승인·주문번호 조회 공용) */
	private static TossPayment donePayment(String orderId, Long amount) {
		return new TossPayment(PAYMENT_KEY, orderId, "DONE", amount,
			OffsetDateTime.now(ZoneOffset.ofHours(9)), HYUNDAI_CREDIT, new TossPayment.Receipt(RECEIPT_URL));
	}

	/** 로그인이 필요한 API라 회원 토큰을 붙인다. 컨트롤러는 토큰 속 회원 ID(@CurrentMember)를 쓴다 */
	private String bearer(long memberId) {
		return "Bearer " + jwtProvider.createAccessToken(memberId, "USER");
	}

	/** 두 달 전에 시작한 월 결제 이용권. 종료일이 한 달쯤 전이고, 만료 처리가 없어 상태는 ACTIVE로 남아 있다 */
	private ResultActions changePlan(long memberId, long planId) throws Exception {
		return mockMvc.perform(put("/api/v1/subscriptions/me/plan")
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
				{"planId":%d}
				""".formatted(planId)));
	}

	/** cancel이 true면 해지 예약, false면 해지 예약 취소 */
	private ResultActions cancellation(long memberId, boolean cancel) throws Exception {
		String url = "/api/v1/subscriptions/me/cancellation";
		return mockMvc.perform((cancel ? put(url) : delete(url)).header(HttpHeaders.AUTHORIZATION, bearer(memberId)));
	}

	private ResultActions changePaymentMethod(long memberId, String authKey) throws Exception {
		return mockMvc.perform(put("/api/v1/subscriptions/me/payment-method")
			.header(HttpHeaders.AUTHORIZATION, bearer(memberId))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
				{"authKey":"%s"}
				""".formatted(authKey)));
	}

	private int changeStatus(long memberId, String authKey) {
		try {
			return changePaymentMethod(memberId, authKey).andReturn().getResponse().getStatus();
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	/** 카드 변경 때 카드 등록창에서 새 카드(신한 체크)를 등록한 것처럼 토스 응답을 준다 */
	private void givenNewCard(String customerKey) {
		given(tossPaymentsClient.issueBillingKey(NEW_AUTH_KEY, customerKey))
			.willReturn(new TossBilling(customerKey, NEW_BILLING_KEY, SHINHAN_CHECK));
	}

	private void saveExpiredSubscription(Long memberId) {
		Subscription ended = Subscription.startPaid(memberId, BASIC, BillingCycle.MONTHLY,
			LocalDate.now().minusMonths(2), null);
		ended.expire(); // 이용기간이 끝나면 스케줄러가 만료한다
		subscriptionRepository.save(ended);
	}

	/** 기업회원(company)이 첫 결제를 마친 이용권 ID */
	private Long paidSubscription() throws Exception {
		confirm(company, orderNo(order(company, BASIC, "MONTHLY", true))).andExpect(status().isOk());
		return subscriptionRepository.findAll().get(0).getSubscriptionId();
	}

	/** 결제일(nextBillingDate)을 due로 옮긴다. 이용기간은 결제일 전날 끝나고, 첫 결제는 이용기간 시작일에 한 것으로 맞춘다 */
	private void dueOn(Long subscriptionId, LocalDate due) {
		LocalDate start = due.minusMonths(1);
		jdbcTemplate.update("""
			UPDATE Subscription SET currentPeriodStart = ?, currentPeriodEnd = ?, nextBillingDate = ?
			WHERE subscriptionId = ?""", start, due.minusDays(1), due, subscriptionId);
		jdbcTemplate.update("UPDATE Payment SET createdAt = ? WHERE subscriptionId = ?", start.atTime(10, 0),
			subscriptionId);
	}

	/** 정기결제 스케줄러를 한 번 돌린다 (테스트에서는 저절로 돌지 않게 빈 껍데기로 바꿔 두었다) */
	private void runRenewal() {
		new SubscriptionRenewalScheduler(subscriptionService).run();
	}

	/** 이 이용권의 정기결제 주문 (첫 결제 주문은 뺀다) */
	private List<Payment> renewalOrders(Long subscriptionId) {
		return paymentRepository.findAll().stream()
			.filter(payment -> subscriptionId.equals(payment.getSubscriptionId()))
			.sorted(Comparator.comparing(Payment::getPaymentId))
			.skip(1)
			.toList();
	}

	private Subscription findSubscription(Long subscriptionId) {
		return subscriptionRepository.findById(subscriptionId).orElseThrow();
	}

	private void rejectApproval() {
		willThrow(TossPaymentsException.rejected("REJECT_CARD_PAYMENT", "한도초과 혹은 잔액부족으로 결제에 실패했습니다.", 403))
			.given(tossPaymentsClient).approveBilling(anyString(), anyString(), anyLong(), anyString(), anyString(), any());
	}

	private void verifyApprovals(int count) {
		verify(tossPaymentsClient, times(count)).approveBilling(anyString(), anyString(), anyLong(), anyString(),
			anyString(), any());
	}

	/** 기업회원은 사업자 인증을 마친 상태로 만든다 (업체 등록·결제의 조건) */
	private Long saveMember(String email, String phone, MemberType memberType) {
		Long memberId = saveUnverifiedMember(email, phone, memberType);
		if (memberType == MemberType.COMPANY) {
			businessVerificationRepository.save(BusinessVerification.approveNow(memberId, "테스트 업체", "테스트",
				"123-45-67891", 1L, LocalDateTime.now()));
		}
		return memberId;
	}

	private Long saveUnverifiedMember(String email, String phone, MemberType memberType) {
		return memberRepository.save(Member.signUp(email, "{noop}password", "테스트", phone, memberType)).getMemberId();
	}

	private Payment findPayment(String orderNo) {
		return paymentRepository.findAll().stream()
			.filter(payment -> payment.getOrderNo().equals(orderNo))
			.findFirst()
			.orElseThrow();
	}

	private String orderNo(ResultActions orderResult) throws Exception {
		return JsonPath.read(orderResult.andReturn().getResponse().getContentAsString(), "$.data.orderNo");
	}

	private String customerKey(ResultActions orderResult) throws Exception {
		return JsonPath.read(orderResult.andReturn().getResponse().getContentAsString(), "$.data.customerKey");
	}
}
