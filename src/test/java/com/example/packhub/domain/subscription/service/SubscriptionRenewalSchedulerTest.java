package com.example.packhub.domain.subscription.service;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;

class SubscriptionRenewalSchedulerTest {

	private final SubscriptionService subscriptionService = mock(SubscriptionService.class);
	private final SubscriptionRenewalScheduler scheduler = new SubscriptionRenewalScheduler(subscriptionService);

	@Test
	void 만료할_이용권을_찾다_오류가_나도_정기결제는_한다() {
		given(subscriptionService.findSubscriptionIdsToExpire()).willThrow(new QueryTimeoutException("DB 응답 없음"));
		given(subscriptionService.findSubscriptionIdsDueForRenewal()).willReturn(List.of(1L, 2L));

		scheduler.run();

		verify(subscriptionService).renew(1L);
		verify(subscriptionService).renew(2L);
	}
}
