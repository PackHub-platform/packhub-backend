package com.example.packhub.global.toss;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.example.packhub.global.toss.dto.TossBilling;
import com.example.packhub.global.toss.dto.TossPayment;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** 토스 API를 실제로 부르지 않고, 보내는 요청 형식과 응답·에러 처리만 확인한다 */
class TossPaymentsClientTest {

	private static final String BASE_URL = "https://api.tosspayments.com";
	private static final String SECRET_KEY = "test_sk_dummy";
	private static final String BILLING_KEY = "billing-key-secret-value";

	private MockRestServiceServer server;
	private TossPaymentsClient client;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder()
			.baseUrl(BASE_URL)
			.defaultHeader(HttpHeaders.AUTHORIZATION, TossPaymentsConfig.basicAuth(SECRET_KEY));
		server = MockRestServiceServer.bindTo(builder).build();
		client = new TossPaymentsClient(builder.build());
	}

	@Test
	void 인증_헤더는_시크릿_키_뒤에_콜론을_붙여_Base64로_인코딩한다() {
		// echo -n 'test_sk_dummy:' | base64
		assertThat(TossPaymentsConfig.basicAuth(SECRET_KEY)).isEqualTo("Basic dGVzdF9za19kdW1teTo=");
	}

	@Test
	void 빌링키_발급은_authKey와_customerKey를_보내고_응답을_읽는다() {
		server.expect(requestTo(BASE_URL + "/v1/billing/authorizations/issue"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(header(HttpHeaders.AUTHORIZATION, "Basic dGVzdF9za19kdW1teTo="))
			.andExpect(content().json("""
				{"authKey":"bln_auth","customerKey":"customer-key-0123456789"}
				"""))
			.andRespond(withSuccess("""
				{"mId":"tosspayments","customerKey":"customer-key-0123456789","method":"카드",
				 "billingKey":"Z_t5vOvQxrj4499PeiJcjen28-V2RyqgYTwN44Rdzk0=",
				 "card":{"issuerCode":"61","acquirerCode":"31","number":"43301234****123*","cardType":"신용","ownerType":"개인"}}
				""", MediaType.APPLICATION_JSON));

		TossBilling billing = client.issueBillingKey("bln_auth", "customer-key-0123456789");

		assertThat(billing.billingKey()).isEqualTo("Z_t5vOvQxrj4499PeiJcjen28-V2RyqgYTwN44Rdzk0=");
		assertThat(billing.card().issuerCode()).isEqualTo("61");
		assertThat(billing.card().number()).isEqualTo("43301234****123*");
		server.verify();
	}

	@Test
	void 자동결제_승인은_주문번호를_멱등키로_보내고_결제_결과를_읽는다() {
		server.expect(requestTo(BASE_URL + "/v1/billing/billing-key-1"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(header("Idempotency-Key", "PH-20261208-000001"))
			.andExpect(headerDoesNotExist("TossPayments-Test-Code"))
			.andExpect(content().json("""
				{"customerKey":"customer-key-0123456789","amount":29000,"orderId":"PH-20261208-000001",
				 "orderName":"PackHub Basic 월간 이용권"}
				"""))
			.andRespond(withSuccess("""
				{"paymentKey":"pay_1","orderId":"PH-20261208-000001","status":"DONE","totalAmount":29000,
				 "approvedAt":"2026-12-08T15:40:49+09:00","type":"BILLING",
				 "card":{"issuerCode":"61","number":"43301234****123*","cardType":"신용"},
				 "receipt":{"url":"https://dashboard.tosspayments.com/receipt"}}
				""", MediaType.APPLICATION_JSON));

		TossPayment payment = client.approveBilling("billing-key-1", "customer-key-0123456789", 29000L,
			"PH-20261208-000001", "PackHub Basic 월간 이용권", null);

		assertThat(payment.isDone()).isTrue();
		assertThat(payment.paymentKey()).isEqualTo("pay_1");
		assertThat(payment.totalAmount()).isEqualTo(29000L);
		assertThat(payment.approvedAt()).isNotNull();
		assertThat(payment.receiptUrl()).isEqualTo("https://dashboard.tosspayments.com/receipt");
		server.verify();
	}

	@Test
	void 테스트_코드를_주면_토스_에러_재현_헤더를_붙인다() {
		server.expect(requestTo(BASE_URL + "/v1/billing/billing-key-1"))
			.andExpect(header("TossPayments-Test-Code", "REJECT_CARD_PAYMENT"))
			.andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON).body("""
				{"code":"REJECT_CARD_PAYMENT","message":"한도초과 혹은 잔액부족으로 결제에 실패했습니다."}
				"""));

		assertThatThrownBy(() -> client.approveBilling("billing-key-1", "customer-key-0123456789", 29000L,
			"PH-20261208-000001", "PackHub Basic 월간 이용권", "REJECT_CARD_PAYMENT"))
			.isInstanceOf(TossPaymentsException.class);
		server.verify();
	}

	@Test
	void 토스가_거절하면_에러_코드와_안내_문구를_담아_던진다() {
		server.expect(requestTo(BASE_URL + "/v1/billing/billing-key-1"))
			.andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON).body("""
				{"code":"REJECT_CARD_PAYMENT","message":"한도초과 혹은 잔액부족으로 결제에 실패했습니다."}
				"""));

		assertThatThrownBy(() -> client.approveBilling("billing-key-1", "customer-key-0123456789", 29000L,
			"PH-20261208-000001", "PackHub Basic 월간 이용권", null))
			.isInstanceOfSatisfying(TossPaymentsException.class, e -> {
				assertThat(e.getCode()).isEqualTo("REJECT_CARD_PAYMENT");
				assertThat(e.getMessage()).isEqualTo("한도초과 혹은 잔액부족으로 결제에 실패했습니다.");
				assertThat(e.isResultUnknown()).isFalse();
			});
	}

	@Test
	void 토스_서버_오류는_결과를_모르는_실패로_던진다() {
		server.expect(requestTo(BASE_URL + "/v1/billing/billing-key-1")).andRespond(withServerError());

		assertThatThrownBy(() -> client.approveBilling("billing-key-1", "customer-key-0123456789", 29000L,
			"PH-20261208-000001", "PackHub Basic 월간 이용권", null))
			.isInstanceOfSatisfying(TossPaymentsException.class, e -> assertThat(e.isResultUnknown()).isTrue());
	}

	@Test
	void 같은_멱등_요청이_처리_중이면_결과를_모르는_실패로_던진다() {
		server.expect(requestTo(BASE_URL + "/v1/billing/billing-key-1"))
			.andRespond(withStatus(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_JSON).body("""
				{"code":"IDEMPOTENT_REQUEST_PROCESSING","message":"이전 멱등 요청이 처리중입니다."}
				"""));

		assertThatThrownBy(() -> client.approveBilling("billing-key-1", "customer-key-0123456789", 29000L,
			"PH-20261208-000001", "PackHub Basic 월간 이용권", null))
			.isInstanceOfSatisfying(TossPaymentsException.class, e -> assertThat(e.isResultUnknown()).isTrue());
	}

	@Test
	void 주문번호로_조회한_결제가_없으면_빈_값이다() {
		server.expect(requestTo(BASE_URL + "/v1/payments/orders/PH-20261208-000001"))
			.andExpect(method(HttpMethod.GET))
			.andExpect(headerDoesNotExist("Idempotency-Key"))
			.andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON).body("""
				{"code":"NOT_FOUND_PAYMENT","message":"존재하지 않는 결제 입니다."}
				"""));

		assertThat(client.findPaymentByOrderId("PH-20261208-000001")).isEmpty();
	}

	@Test
	void 응답이_없으면_결과를_모르는_실패로_던지고_빌링키는_예외에_남지_않는다() {
		server.expect(requestTo(BASE_URL + "/v1/billing/" + BILLING_KEY)).andRespond(request -> {
			throw new SocketTimeoutException("Read timed out");
		});

		assertThatThrownBy(() -> client.approveBilling(BILLING_KEY, "customer-key-0123456789", 29000L,
			"PH-20261208-000001", "PackHub Basic 월간 이용권", null))
			.isInstanceOfSatisfying(TossPaymentsException.class, e -> {
				assertThat(e.isResultUnknown()).isTrue();
				assertThat(e.getCause()).isInstanceOf(SocketTimeoutException.class);
				assertThat(fullTrace(e)).doesNotContain(BILLING_KEY);
			});
	}

	@Test
	void 토스_서버_오류와_거절도_빌링키는_예외에_남지_않는다() {
		server.expect(requestTo(BASE_URL + "/v1/billing/" + BILLING_KEY)).andRespond(withServerError());
		server.expect(requestTo(BASE_URL + "/v1/billing/" + BILLING_KEY))
			.andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON).body("""
				{"code":"INVALID_REQUEST","message":"잘못된 요청입니다."}
				"""));

		assertThatThrownBy(() -> client.deleteBillingKey(BILLING_KEY))
			.isInstanceOfSatisfying(TossPaymentsException.class, e -> {
				assertThat(e.getHttpStatus()).isEqualTo(500);
				assertThat(fullTrace(e)).doesNotContain(BILLING_KEY);
			});
		assertThatThrownBy(() -> client.deleteBillingKey(BILLING_KEY))
			.isInstanceOfSatisfying(TossPaymentsException.class, e -> {
				assertThat(e.getHttpStatus()).isEqualTo(400);
				assertThat(fullTrace(e)).doesNotContain(BILLING_KEY);
			});
	}

	/** 로그에 예외를 남길 때 찍히는 내용 (원인까지 포함한 스택 트레이스) */
	private static String fullTrace(Throwable e) {
		StringWriter out = new StringWriter();
		e.printStackTrace(new PrintWriter(out));
		return out.toString();
	}
}
