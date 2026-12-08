package com.example.packhub.global.toss;

import com.example.packhub.global.toss.dto.TossBilling;
import com.example.packhub.global.toss.dto.TossError;
import com.example.packhub.global.toss.dto.TossPayment;
import java.util.Optional;
import java.util.UUID;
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
	 * 같은 요청이 두 번 결제되지 않도록 멱등키를 붙인다.
	 */
	public TossPayment approveBilling(String billingKey, String customerKey, long amount, String orderId,
		String orderName) {
		return call(() -> tossRestClient.post()
			.uri("/v1/billing/{billingKey}", billingKey)
			.header(IDEMPOTENCY_KEY, UUID.randomUUID().toString())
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
			if (e.getCause() instanceof RestClientResponseException responseException
				&& responseException.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND)) {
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

	private <T> T call(Supplier<T> request) {
		try {
			return request.get();
		} catch (HttpClientErrorException e) {
			TossError error = errorOf(e);
			if (IDEMPOTENT_REQUEST_PROCESSING.equals(error.code())) {
				throw TossPaymentsException.unknown(error.code(), error.message(), e);
			}
			log.warn("토스페이먼츠 요청 거절: status={}, code={}, message={}", e.getStatusCode(), error.code(),
				error.message());
			throw TossPaymentsException.rejected(error.code(), error.message(), e);
		} catch (HttpServerErrorException e) {
			TossError error = errorOf(e);
			log.error("토스페이먼츠 서버 오류: status={}, code={}", e.getStatusCode(), error.code(), e);
			throw TossPaymentsException.unknown(error.code(), error.message(), e);
		} catch (ResourceAccessException e) {
			log.error("토스페이먼츠 응답 없음 (타임아웃·네트워크)", e);
			throw TossPaymentsException.unknown(null, "결제사 응답이 없습니다.", e);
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
