-- 의뢰(게시글) 필터 3·4·5 값 (2026-12-03 결정: 의뢰마다 따로 받는다). ERD 파일·ERDCloud에는 아직 미반영.
-- 고른 값마다 한 행이고, 같은 글에 같은 값은 한 번만 들어간다. 코드는 enum 상수 이름이다.

-- 필터 4 지역 (Region)
CREATE TABLE `PostRegion` (
	`postRegionId`	BIGINT	NOT NULL	AUTO_INCREMENT,
	`postId`	BIGINT	NOT NULL,
	`region`	VARCHAR(30)	NOT NULL	COMMENT '지역 권역 코드(Region)',
	`createdAt`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP,
	`updatedAt`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP,
	PRIMARY KEY (`postRegionId`),
	CONSTRAINT `UK_POSTREGION_POST_REGION` UNIQUE (`postId`, `region`),
	INDEX `IDX_POSTREGION_REGION` (`region`)
);

-- 필터 3 제작·거래 조건 (ProductionCondition). 이 의뢰에 필요한 조건
CREATE TABLE `PostProductionCondition` (
	`postProductionConditionId`	BIGINT	NOT NULL	AUTO_INCREMENT,
	`postId`	BIGINT	NOT NULL,
	`productionCondition`	VARCHAR(30)	NOT NULL	COMMENT '제작·거래 조건 코드(ProductionCondition)',
	`createdAt`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP,
	`updatedAt`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP,
	PRIMARY KEY (`postProductionConditionId`),
	CONSTRAINT `UK_POSTPRODUCTIONCONDITION_POST_CONDITION` UNIQUE (`postId`, `productionCondition`),
	INDEX `IDX_POSTPRODUCTIONCONDITION_CONDITION` (`productionCondition`)
);

-- 필터 5 인증 (CertificationType). 이 의뢰에 필요한 인증
CREATE TABLE `PostCertification` (
	`postCertificationId`	BIGINT	NOT NULL	AUTO_INCREMENT,
	`postId`	BIGINT	NOT NULL,
	`certType`	VARCHAR(30)	NOT NULL	COMMENT '인증 종류 코드(CertificationType)',
	`createdAt`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP,
	`updatedAt`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP,
	PRIMARY KEY (`postCertificationId`),
	CONSTRAINT `UK_POSTCERTIFICATION_POST_CERTTYPE` UNIQUE (`postId`, `certType`),
	INDEX `IDX_POSTCERTIFICATION_CERTTYPE` (`certType`)
);
