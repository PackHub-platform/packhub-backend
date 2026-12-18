-- 아이디 찾기·비밀번호 재설정 (2-2, 2026-12-18 결정). ERD 파일·ERDCloud에는 아직 미반영.
-- 번호는 같은 날 열린 PR들(V20261218_1500 공지, V20261218_2000 구독 만료)보다 뒤로 둔다.

-- 같은 이메일·번호라도 가입용 인증번호로 비밀번호를 바꾸지 못하게 용도를 나눈다. 기존 행은 모두 가입용이다
ALTER TABLE `VerificationCode`
	ADD COLUMN `purpose` VARCHAR(30) NOT NULL DEFAULT 'SIGNUP' COMMENT '용도: SIGNUP, FIND_ID, RESET_PASSWORD' AFTER `target`,
	-- 비밀번호 재설정: 인증을 마치면 주는 1회용 토큰의 해시 (원문은 저장하지 않는다)
	ADD COLUMN `resetTokenHash` VARCHAR(255) NULL COMMENT '비밀번호 재설정 토큰 해시(SHA-256)',
	ADD COLUMN `consumedAt` DATETIME NULL COMMENT '재설정 토큰을 쓴 시각 (한 번 쓰면 끝)';

-- 발송·확인 때 "이 수단·대상·용도의 가장 최근 인증번호"를 찾는다
DROP INDEX `IDX_VerificationCode_channel_target` ON `VerificationCode`;
CREATE INDEX `IDX_VerificationCode_channel_target_purpose` ON `VerificationCode` (`channel`, `target`, `purpose`);
CREATE UNIQUE INDEX `UK_VerificationCode_resetTokenHash` ON `VerificationCode` (`resetTokenHash`);
