package com.example.packhub.domain.post.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 구인구직 전용 정보 (Post와 1:1, 구인·구직 공용, 피그마 6-4·6-5). 구인과 구직은 Post.postType으로 나눈다.
 * 칸은 같고 화면 이름만 다르다 (구인 "직무·급여·지역" ↔ 구직 "희망직무·희망금액·희망지역").
 * 먼저 저장한 Post의 postId를 그대로 PK로 쓴다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostJob {

	@Id
	private Long postId;

	/** 직무 / 희망직무 (예: 그라비아 인쇄) */
	@Column(length = 100)
	private String jobRole;

	/** 고용형태 (예: 정규직). 값 목록이 아니라 글자이고, 검색은 필터 3으로 한다 */
	@Column(length = 50)
	private String employmentType;

	/** 급여 / 희망금액 (예: 연봉 4,500만 원 이상) */
	@Column(length = 100)
	private String salaryText;

	/** 지역 / 희망지역 (예: 파주 · 고양 · 김포) */
	@Column(length = 100)
	private String workRegion;

	/** 경력 (예: 7년, 신입, 경력 무관) */
	@Column(length = 50)
	private String careerText;

	/** 출근일자 (예: 즉시 가능) */
	@Column(length = 50)
	private String startDateText;

	/** 교대근무 (예: 협의 가능) */
	@Column(length = 50)
	private String shiftWork;

	@Builder
	private PostJob(Long postId, String jobRole, String employmentType, String salaryText, String workRegion,
		String careerText, String startDateText, String shiftWork) {
		this.postId = postId;
		this.jobRole = jobRole;
		this.employmentType = employmentType;
		this.salaryText = salaryText;
		this.workRegion = workRegion;
		this.careerText = careerText;
		this.startDateText = startDateText;
		this.shiftWork = shiftWork;
	}

	/** 수정. 같은 글(postId)의 구인구직 정보를 source 값으로 모두 바꾼다 */
	public void update(PostJob source) {
		this.jobRole = source.jobRole;
		this.employmentType = source.employmentType;
		this.salaryText = source.salaryText;
		this.workRegion = source.workRegion;
		this.careerText = source.careerText;
		this.startDateText = source.startDateText;
		this.shiftWork = source.shiftWork;
	}
}
