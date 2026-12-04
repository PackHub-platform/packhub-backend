package com.example.packhub.domain.company.entity;

import com.example.packhub.domain.filter.entity.ProductionCondition;
import com.example.packhub.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 업체가 가능한 제작·거래 조건(필터 3). 고른 값마다 한 행이고, 같은 업체에 같은 값은 한 번만 저장한다 (UNIQUE).
 * 저장한 순서(행 번호 순서)가 등록할 때 보낸 순서다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CompanyProductionCondition extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long companyProductionConditionId;

	@Column(nullable = false)
	private Long companyId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private ProductionCondition productionCondition;

	public static CompanyProductionCondition of(Long companyId, ProductionCondition productionCondition) {
		CompanyProductionCondition entity = new CompanyProductionCondition();
		entity.companyId = companyId;
		entity.productionCondition = productionCondition;
		return entity;
	}
}
