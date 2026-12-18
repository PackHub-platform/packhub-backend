package com.example.packhub.domain.post.entity;

import com.example.packhub.domain.filter.entity.JobCondition;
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
 * 구인구직 글의 추가조건(구인구직 필터 3). 고른 값마다 한 행이고, 같은 글에 같은 값은 한 번만 저장한다 (UNIQUE).
 * 저장한 순서(행 번호 순서)가 등록할 때 보낸 순서다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostJobCondition extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long postJobConditionId;

	@Column(nullable = false)
	private Long postId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private JobCondition jobCondition;

	public static PostJobCondition of(Long postId, JobCondition jobCondition) {
		PostJobCondition entity = new PostJobCondition();
		entity.postId = postId;
		entity.jobCondition = jobCondition;
		return entity;
	}
}
