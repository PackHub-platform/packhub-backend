package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.post.entity.PostStatus;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 구인구직 목록 카드. 구인·구직이 같은 모양이고 화면마다 쓰는 칸만 다르다.
 * - 구인 글 카드 (피그마 6-1-b): 업체명 · 분야(jobRole) · 경력 · 고용형태 · 지역
 * - 구직 글 카드 (피그마 6-1-a): 경력 배지 · 제목 · 희망직무 · 희망지역 · 보유기술(skills) · 출근가능
 *
 * @param companyId   구인 글의 업체. 구직 글은 null
 * @param companyName 구인 글의 업체명. 구직 글은 null
 * @param companyLogoUrl 구인 글의 업체 로고 조회용 주소(1시간 유효). 구직 글이나 로고가 없는 업체는 null
 * @param skills      필요기술 / 보유기술. 입력한 순서대로다
 */
public record JobSummaryResponse(
	Long postId,
	String title,
	PostStatus status,
	Long companyId,
	String companyName,
	String companyLogoUrl,
	String jobRole,
	String employmentType,
	String workRegion,
	String careerText,
	String startDateText,
	List<String> skills,
	LocalDateTime createdAt,
	boolean favorited
) {

	/** 조회 쿼리에서 쓴다. 로고·기술·favorited는 서비스에서 채운다 */
	public JobSummaryResponse(Long postId, String title, PostStatus status, Long companyId, String companyName,
		String jobRole, String employmentType, String workRegion, String careerText, String startDateText,
		LocalDateTime createdAt) {
		this(postId, title, status, companyId, companyName, null, jobRole, employmentType, workRegion, careerText,
			startDateText, List.of(), createdAt, false);
	}

	public JobSummaryResponse with(String companyLogoUrl, List<String> skills, boolean favorited) {
		return new JobSummaryResponse(postId, title, status, companyId, companyName, companyLogoUrl, jobRole, employmentType,
			workRegion, careerText, startDateText, skills, createdAt, favorited);
	}
}
