-- 정기결제(11-10) 전에는 이용기간이 끝난 이용권도 ACTIVE로 남았고, 이용 중인지는 종료일로만 판단했다.
-- 11-10부터 ACTIVE는 날짜와 상관없이 이용 중이고 결제일이 지나면 정기결제 대상이라, 이런 행을 그대로 두면
-- 끝난 이용권이 다시 이용 중으로 보이고 결제된다. 예전 규칙대로 이미 끝난 것으로 만료 처리한다.
-- 정기결제는 이 배포로 처음 생기므로 지금 결제를 기다리는 정상 이용권은 없다. 카드(빌링키)는 그대로 둔다.
UPDATE `Subscription`
SET `status`          = 'EXPIRED',
    `autoRenew`       = FALSE,
    `nextBillingDate` = NULL,
    `pendingPlanId`   = NULL,
    `updatedAt`       = NOW()
WHERE `status` = 'ACTIVE'
  AND `currentPeriodEnd` < CURRENT_DATE;
