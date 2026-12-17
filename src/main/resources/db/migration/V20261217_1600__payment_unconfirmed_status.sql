-- 결제 상태에 UNCONFIRMED(승인 결과 확인 필요) 추가 (2026-12-17 결정)
-- 타임아웃 등으로 토스 승인 결과를 모를 때 실패로 두지 않고, 토스에 다시 조회해 PAID·FAILED로 확정한다
ALTER TABLE `Payment`
	MODIFY `status` VARCHAR(30) NOT NULL COMMENT '상태: PENDING, UNCONFIRMED, PAID, FAILED, CANCELED, REFUNDED';
