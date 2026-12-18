package com.example.packhub.domain.post.entity;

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
 * 구인구직 글의 기술·자격 한 줄 (피그마 6-4·6-5 "기술 및 자격"). 입력 칸 한 줄이 한 행이다.
 * sortOrder는 종류(qualType)마다 1부터, 화면에 입력한 순서다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostJobQualification extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long postJobQualificationId;

	@Column(nullable = false)
	private Long postId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private QualificationType qualType;

	@Column(nullable = false, length = 200)
	private String content;

	@Column(nullable = false)
	private Integer sortOrder;

	public static PostJobQualification of(Long postId, QualificationType qualType, String content, int sortOrder) {
		PostJobQualification entity = new PostJobQualification();
		entity.postId = postId;
		entity.qualType = qualType;
		entity.content = content;
		entity.sortOrder = sortOrder;
		return entity;
	}
}
