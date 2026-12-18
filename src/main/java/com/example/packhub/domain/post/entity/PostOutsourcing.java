package com.example.packhub.domain.post.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 외주 전용 정보 (Post와 1:1, 피그마 8-3). PostRequest와 같은 방식으로, 먼저 저장한 Post의 postId를 그대로 PK로 쓴다.
 * 표는 처음 DB(V1__init.sql)에 이미 있어서 마이그레이션 없이 엔티티만 붙였다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostOutsourcing {

	@Id
	private Long postId;

	// 작업대상 및 기본사양
	@Column(length = 100)
	private String workTarget;

	@Column(length = 100)
	private String requiredProcess;

	/** 1급지. 뜻은 기획 확인 중이라 글자 그대로 받는다 */
	@Column(length = 100)
	private String grade1;

	/** 2급지. 뜻은 기획 확인 중이라 글자 그대로 받는다 */
	@Column(length = 100)
	private String grade2;

	/** 원단 목(폭) */
	@Column(length = 50)
	private String fabricWidth;

	@Column(length = 100)
	private String workQuantity;

	@Column(length = 200)
	private String suppliedMaterial;

	@Column(length = 100)
	private String finishedForm;

	/** 가공단가. "협의"처럼 글자로도 쓰는 표시용 문구다 */
	@Column(length = 100)
	private String unitPriceText;

	// 작업일정 및 운송조건
	/** 납기예정 */
	private LocalDate desiredDeliveryDate;

	/** 작업예정 */
	private LocalDate workStartDate;

	/** 자재준비 */
	private LocalDate materialReadyDate;

	/** 출고지 (자재 출고지) */
	@Column(length = 100)
	private String materialOrigin;

	/** 자재운송 */
	@Column(length = 100)
	private String materialTransport;

	/** 제품인수 */
	@Column(length = 100)
	private String productPickup;

	@Builder
	private PostOutsourcing(Long postId, String workTarget, String requiredProcess, String grade1, String grade2,
		String fabricWidth, String workQuantity, String suppliedMaterial, String finishedForm, String unitPriceText,
		LocalDate desiredDeliveryDate, LocalDate workStartDate, LocalDate materialReadyDate, String materialOrigin,
		String materialTransport, String productPickup) {
		this.postId = postId;
		this.workTarget = workTarget;
		this.requiredProcess = requiredProcess;
		this.grade1 = grade1;
		this.grade2 = grade2;
		this.fabricWidth = fabricWidth;
		this.workQuantity = workQuantity;
		this.suppliedMaterial = suppliedMaterial;
		this.finishedForm = finishedForm;
		this.unitPriceText = unitPriceText;
		this.desiredDeliveryDate = desiredDeliveryDate;
		this.workStartDate = workStartDate;
		this.materialReadyDate = materialReadyDate;
		this.materialOrigin = materialOrigin;
		this.materialTransport = materialTransport;
		this.productPickup = productPickup;
	}

	/** 수정. 같은 글(postId)의 외주 정보를 source 값으로 모두 바꾼다 */
	public void update(PostOutsourcing source) {
		this.workTarget = source.workTarget;
		this.requiredProcess = source.requiredProcess;
		this.grade1 = source.grade1;
		this.grade2 = source.grade2;
		this.fabricWidth = source.fabricWidth;
		this.workQuantity = source.workQuantity;
		this.suppliedMaterial = source.suppliedMaterial;
		this.finishedForm = source.finishedForm;
		this.unitPriceText = source.unitPriceText;
		this.desiredDeliveryDate = source.desiredDeliveryDate;
		this.workStartDate = source.workStartDate;
		this.materialReadyDate = source.materialReadyDate;
		this.materialOrigin = source.materialOrigin;
		this.materialTransport = source.materialTransport;
		this.productPickup = source.productPickup;
	}
}
