package com.example.packhub.global.toss;

import com.example.packhub.global.toss.dto.TossBilling;
import com.example.packhub.global.toss.dto.TossError;
import com.example.packhub.global.toss.dto.TossPayment;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * 토스페이먼츠 서버 API 호출 (자동결제·결제 조회). 시크릿 키를 쓰므로 서버에서만 호출한다.
 * 문서: https://docs.tosspayments.com/reference#자동결제
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TossPaymentsClient {

	private static final String IDEMPOTENCY_KEY = "Idempotency-Key";
	public static final String TEST_CODE = "TossPayments-Test-Code";
	/** 첫 요청이 아직 처리 중일 때 같은 멱등키로 다시 보내면 돌아온다. 결과를 아직 모르는 상태다 */
	private static final String IDEMPOTENT_REQUEST_PROCESSING = "IDEMPOTENT_REQUEST_PROCESSING";

	private final RestClient tossRestClient;

	/** 카드 등록창(requestBillingAuth)이 돌려준 authKey로 빌링키를 발급받는다. POST /v1/billing/authorizations/issue */
	public TossBilling issueBillingKey(String authKey, String customerKey) {
		return call(() -> tossRestClient.post()
			.uri("/v1/billing/authorizations/issue")
			.body(new IssueBillingKeyRequest(authKey, customerKey))
			.retrieve()
			.body(TossBilling.class));
	}

	/**
	 * 빌링키로 결제를 승인한다. POST /v1/billing/{billingKey}
	 * 같은 주문이 두 번 결제되지 않도록 주문번호를 멱등키로 쓴다. 같은 주문을 다시 보내면 토스가 첫 결과를 돌려준다.
	 *
	 * @param testCode 토스 에러를 재현할 에러 코드 (TossPayments-Test-Code 헤더). 없으면 null. 테스트 키에서만 동작하고 라이브 키에서는 토스가 무시한다
	 */
	public TossPayment approveBilling(String billingKey, String customerKey, long amount, String orderId,
		String orderName, String testCode) {
		return call(() -> tossRestClient.post()
			.uri("/v1/billing/{billingKey}", billingKey)
			.header(IDEMPOTENCY_KEY, orderId)
			.headers(headers -> {
				if (testCode != null) {
					headers.set(TEST_CODE, testCode);
				}
			})
			.body(new ApproveBillingRequest(customerKey, amount, orderId, orderName))
			.retrieve()
			.body(TossPayment.class));
	}

	/** 승인된 결제를 주문번호로 조회한다. 결제가 없으면 빈 값. GET /v1/payments/orders/{orderId} */
	public Optional<TossPayment> findPaymentByOrderId(String orderId) {
		try {
			return Optional.ofNullable(call(() -> tossRestClient.get()
				.uri("/v1/payments/orders/{orderId}", orderId)
				.retrieve()
				.body(TossPayment.class)));
		} catch (TossPaymentsException e) {
			if (Integer.valueOf(HttpStatus.NOT_FOUND.value()).equals(e.getHttpStatus())) {
				return Optional.empty();
			}
			throw e;
		}
	}

	/** 더 이상 쓰지 않는 빌링키를 지운다. DELETE /v1/billing/{billingKey} */
	public void deleteBillingKey(String billingKey) {
		call(() -> tossRestClient.delete()
			.uri("/v1/billing/{billingKey}", billingKey)
			.retrieve()
			.toBodilessEntity());
	}

	/**
	 * Spring 예외의 메시지에는 요청 주소가 들어 있고, 승인·삭제 주소에는 빌링키가 있다.
	 * 그래서 Spring 예외는 로그에 남기지도, TossPaymentsException의 원인으로 붙이지도 않는다.
	 */
	private <T> T call(Supplier<T> request) {
		try {
			return request.get();
		} catch (HttpClientErrorException e) {
			TossError error = errorOf(e);
			int status = e.getStatusCode().value();
			if (IDEMPOTENT_REQUEST_PROCESSING.equals(error.code())) {
				throw TossPaymentsException.unknown(error.code(), error.message(), status);
			}
			log.warn("토스페이먼츠 요청 거절: status={}, code={}, message={}", status, error.code(), error.message());
			throw TossPaymentsException.rejected(error.code(), error.message(), status);
		} catch (HttpServerErrorException e) {
			TossError error = errorOf(e);
			int status = e.getStatusCode().value();
			log.error("토스페이먼츠 서버 오류: status={}, code={}", status, error.code());
			throw TossPaymentsException.unknown(error.code(), error.message(), status);
		} catch (ResourceAccessException e) {
			// 가장 안쪽 원인(예: SocketTimeoutException "Read timed out")에는 요청 주소가 없다
			Throwable cause = e.getMostSpecificCause() == e ? null : e.getMostSpecificCause();
			log.error("토스페이먼츠 응답 없음 (타임아웃·네트워크): {}", String.valueOf(cause));
			throw TossPaymentsException.noResponse("결제사 응답이 없습니다.", cause);
		}
	}

	private static TossError errorOf(RestClientResponseException e) {
		try {
			TossError error = e.getResponseBodyAs(TossError.class);
			if (error != null) {
				return error;
			}
		} catch (RuntimeException ignored) {
			// 에러 본문이 JSON이 아니면 아래 기본값을 쓴다
		}
		return new TossError(null, "결제사 요청이 실패했습니다.");
	}

	private record IssueBillingKeyRequest(String authKey, String customerKey) {
	}

	private record ApproveBillingRequest(String customerKey, long amount, String orderId, String orderName) {
	}
}
