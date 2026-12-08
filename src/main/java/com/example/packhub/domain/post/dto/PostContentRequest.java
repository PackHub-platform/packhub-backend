package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.company.entity.CertificationType;
import com.example.packhub.domain.filter.entity.ProductionCondition;
import com.example.packhub.domain.filter.entity.Region;
import java.util.List;

/**
 * 게시판(의뢰·외주·구인구직·중고장터) 등록·수정 요청이 공통으로 가지는 값.
 * 각 게시판의 요청 record가 이 인터페이스를 구현하면, 카테고리·필터·첨부 저장은 PostContentService 하나가 맡는다.
 * record의 칸 이름이 아래 메서드 이름과 같으면 따로 구현하지 않아도 된다 (record가 같은 이름의 메서드를 만들어 주기 때문).
 */
public interface PostContentRequest {

	/** 카테고리 소분류 ID 목록. 1개 이상 */
	List<Long> categoryIds();

	/** 첨부 파일 ID 목록. 목록 순서가 화면 순서다. 없으면 빈 배열 */
	List<Long> fileIds();

	/** 필터 4 지역 권역. 없으면 빈 배열 */
	List<Region> regions();

	/** 필터 3 제작·거래 조건. 없으면 빈 배열 */
	List<ProductionCondition> productionConditions();

	/** 필터 5 인증. 없으면 빈 배열 */
	List<CertificationType> certTypes();
}
