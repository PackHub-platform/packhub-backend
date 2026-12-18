-- 업체 카테고리 여러 개 선택 (2026-12-01 결정). ERD 파일·ERDCloud에는 아직 미반영.

-- 업체가 고른 소분류마다 한 행이다. 같은 업체에 같은 소분류가 두 번 들어가지 않게 한다
ALTER TABLE `CompanyCategory`
	MODIFY COLUMN `categoryId` BIGINT NOT NULL COMMENT '카테고리(소분류). 업체당 여러 개',
	ADD CONSTRAINT `UK_COMPANYCATEGORY_COMPANY_CATEGORY` UNIQUE (`companyId`, `categoryId`);
