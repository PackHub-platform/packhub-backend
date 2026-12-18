package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.post.entity.PostType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 구인구직 글 종류. API는 /api/v1/jobs 하나이고 이 값으로 나눈다 (중고장터 tradeType과 같은 방식, 2026-12-07 결정).
 * DB에는 Post.postType(JOB_OFFER·JOB_SEEK)으로 저장한다.
 */
@Getter
@RequiredArgsConstructor
public enum JobType {
	/** 구인 (사람을 찾는 글, 업체를 등록한 기업회원만 쓴다) */
	OFFER(PostType.JOB_OFFER),
	/** 구직 (일자리를 찾는 글, 로그인한 회원이면 누구나 쓴다) */
	SEEK(PostType.JOB_SEEK);

	private final PostType postType;

	/** 구인구직 글이 아니면 null */
	public static JobType from(PostType postType) {
		for (JobType type : values()) {
			if (type.postType == postType) {
				return type;
			}
		}
		return null;
	}
}
