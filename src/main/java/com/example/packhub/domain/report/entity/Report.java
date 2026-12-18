package com.example.packhub.domain.report.entity;

import com.example.packhub.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 신고 (14-1). 관리자가 처리한다 (15-5). 대상은 targetType + targetId로 가리킨다 (FK 없음) */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Report extends BaseTimeEntity {

	/** targetSnapshot 컬럼 길이 */
	public static final int SNAPSHOT_LENGTH = 200;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long reportId;

	@Column(nullable = false)
	private Long reporterId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private ReportTargetType targetType;

	@Column(nullable = false)
	private Long targetId;

	/** 신고 당시 대상 정보. 대상이 나중에 바뀌거나 지워져도 갱신하지 않는다 */
	@Column(length = SNAPSHOT_LENGTH)
	private String targetSnapshot;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private ReportReason reason;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String content;

	private Long evidenceFileId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private ReportStatus status;

	@Enumerated(EnumType.STRING)
	@Column(length = 30)
	private ReportAction action;

	@Column(length = 1000)
	private String adminMemo;

	/** 처리한 관리자 */
	private Long handledBy;

	private LocalDateTime handledAt;

	public static Report submit(Long reporterId, ReportTargetType targetType, Long targetId, String targetSnapshot,
		ReportReason reason, String content, Long evidenceFileId) {
		Report report = new Report();
		report.reporterId = reporterId;
		report.targetType = targetType;
		report.targetId = targetId;
		report.targetSnapshot = targetSnapshot;
		report.reason = reason;
		report.content = content;
		report.evidenceFileId = evidenceFileId;
		report.status = ReportStatus.PENDING;
		return report;
	}

	public boolean isPending() {
		return status == ReportStatus.PENDING;
	}

	/** 정상(NONE)이면 REJECTED, 숨김·삭제면 RESOLVED */
	public void handle(Long adminId, ReportAction action, String adminMemo, LocalDateTime now) {
		this.action = action;
		this.adminMemo = adminMemo;
		this.handledBy = adminId;
		this.handledAt = now;
		this.status = action == ReportAction.NONE ? ReportStatus.REJECTED : ReportStatus.RESOLVED;
	}
}
