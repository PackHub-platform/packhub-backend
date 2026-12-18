-- 게시글 카테고리 여러 개 선택 (2026-12-02 결정). ERD 파일·ERDCloud에는 아직 미반영.
-- 업체(CompanyCategory)와 같은 방식으로, 글이 고른 소분류마다 한 행을 둔다.

CREATE TABLE `PostCategory` (
	`postCategoryId`	BIGINT	NOT NULL	AUTO_INCREMENT,
	`postId`	BIGINT	NOT NULL,
	`categoryId`	BIGINT	NOT NULL	COMMENT '카테고리(소분류). 글당 여러 개',
	`createdAt`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP,
	`updatedAt`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP,
	PRIMARY KEY (`postCategoryId`),
	-- 같은 글에 같은 소분류가 두 번 들어가지 않게 한다
	CONSTRAINT `UK_POSTCATEGORY_POST_CATEGORY` UNIQUE (`postId`, `categoryId`),
	-- 목록에서 카테고리로 글을 찾을 때 쓴다
	INDEX `IDX_POSTCATEGORY_CATEGORY` (`categoryId`)
);

-- 지금까지 글에 하나씩 저장한 카테고리를 옮긴다
INSERT INTO `PostCategory` (`postId`, `categoryId`)
SELECT `postId`, `categoryId`
FROM `Post`
WHERE `categoryId` IS NOT NULL;

-- 카테고리는 PostCategory에만 둔다
ALTER TABLE `Post` DROP COLUMN `categoryId`;
