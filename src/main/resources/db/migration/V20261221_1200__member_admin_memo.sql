-- 관리자 회원 관리의 변경 사유 (15-2·15-3, 2026-12-20 대표님 결정). ERD 파일·ERDCloud에는 아직 미반영.
-- 팝업을 다시 열면 가장 최근에 저장한 사유가 보여야 한다. 회원당 1행이고 저장할 때마다 덮어쓴다.
-- 정지·해제 사유의 이력은 MemberStatusHistory에 따로 남는다.
CREATE TABLE `MemberAdminMemo` (
	`memberAdminMemoId`	BIGINT	NOT NULL	AUTO_INCREMENT,
	`memberId`	BIGINT	NOT NULL	COMMENT '대상 회원 (회원당 1개)',
	`memo`	VARCHAR(500)	NOT NULL	COMMENT '관리자 변경 사유. 저장할 때마다 덮어쓴다',
	`updatedBy`	BIGINT	NOT NULL	COMMENT '마지막으로 저장한 관리자 memberId',
	`createdAt`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP,
	`updatedAt`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP,
	PRIMARY KEY (`memberAdminMemoId`),
	CONSTRAINT `UK_MemberAdminMemo_memberId` UNIQUE (`memberId`)
);
