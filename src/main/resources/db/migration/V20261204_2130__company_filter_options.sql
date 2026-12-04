-- 업체 필터 3·4 값 (2026-12-04 결정: 연결표로 여러 개, 선택 입력, 전국은 의뢰와 같은 규칙). ERD 파일·ERDCloud에는 아직 미반영.
-- 고른 값마다 한 행이고, 같은 업체에 같은 값은 한 번만 들어간다. 코드는 enum 상수 이름이다.

-- 필터 4 지역 (Region)
CREATE TABLE `CompanyRegion` (
	`companyRegionId`	BIGINT	NOT NULL	AUTO_INCREMENT,
	`companyId`	BIGINT	NOT NULL,
	`region`	VARCHAR(30)	NOT NULL	COMMENT '지역 권역 코드(Region)',
	`createdAt`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP,
	`updatedAt`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP,
	PRIMARY KEY (`companyRegionId`),
	CONSTRAINT `UK_COMPANYREGION_COMPANY_REGION` UNIQUE (`companyId`, `region`),
	INDEX `IDX_COMPANYREGION_REGION` (`region`)
);

-- 필터 3 제작·거래 조건 (ProductionCondition). 업체가 가능한 조건
CREATE TABLE `CompanyProductionCondition` (
	`companyProductionConditionId`	BIGINT	NOT NULL	AUTO_INCREMENT,
	`companyId`	BIGINT	NOT NULL,
	`productionCondition`	VARCHAR(30)	NOT NULL	COMMENT '제작·거래 조건 코드(ProductionCondition)',
	`createdAt`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP,
	`updatedAt`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP,
	PRIMARY KEY (`companyProductionConditionId`),
	CONSTRAINT `UK_COMPANYPRODUCTIONCONDITION_COMPANY_CONDITION` UNIQUE (`companyId`, `productionCondition`),
	INDEX `IDX_COMPANYPRODUCTIONCONDITION_CONDITION` (`productionCondition`)
);
