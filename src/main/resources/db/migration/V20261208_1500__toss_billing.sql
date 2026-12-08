-- 토스페이먼츠 자동결제(빌링) 연동 (2026-12-08 결정)
-- customerKey: 토스에 회원을 알려주는 구매자 ID. 추측할 수 없는 UUID로 첫 결제 요청 때 만들고 계속 쓴다 (토스 규칙: 22~255자)
ALTER TABLE `Member`
	ADD COLUMN `customerKey` VARCHAR(64) NULL COMMENT '토스페이먼츠 구매자 ID(UUID). 첫 결제 요청 때 만든다' AFTER `memberType`,
	ADD CONSTRAINT `UK_MEMBER_CUSTOMERKEY` UNIQUE (`customerKey`);

-- 토스 paymentKey는 최대 200자이고 대소문자를 구분하는 불투명한 값이라 ascii_bin으로 저장한다 (토스 문서 권장)
ALTER TABLE `Payment`
	MODIFY `pgTransactionId` VARCHAR(200) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '토스페이먼츠 paymentKey';

-- 빌링키(최대 200자)를 AES-256-GCM으로 암호화하면 Base64로 300자 안팎이 된다
ALTER TABLE `PaymentMethod`
	MODIFY `pgBillingKey` VARCHAR(500) NOT NULL COMMENT 'PG 빌링키(AES-256-GCM 암호화, Base64). 카드번호 원문 저장 금지';
