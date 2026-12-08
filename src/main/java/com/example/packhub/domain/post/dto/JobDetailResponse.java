package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.filter.dto.JobConditionResponse;
import com.example.packhub.domain.filter.dto.RegionResponse;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostJob;
import com.example.packhub.domain.post.entity.PostStatus;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 구인구직 상세 (피그마 6-3 구인글 상세, 6-2 구직공고 상세). 수정 화면도 이 응답으로 불러온다.
 *
 * @param jobType       OFFER(구인) 또는 SEEK(구직)
 * @param jobConditions 구인구직 필터 3 추가조건. 고른 순서대로다
 * @param writer        작성자. 구인 글이면 업체 정보, 구직 글이면 companyId·name·industry가 null
 * @param contact       구인자(담당자) / 구직자 정보. 작성자의 현재 회원정보에서 읽는다
 * @param skills        필요기술 / 보유기술. 입력한 순서대로다
 * @param certificates  자격 및 교육. 입력한 순서대로다
 * @param attachments   사진(IMAGE)과 첨부(DOCUMENT, 이력서 등). attachType으로 나눠 그린다
 */
public record JobDetailResponse(
	Long postId,
	JobType jobType,
	String title,
	String content,
	PostStatus status,
	List<PostCategoryResponse> categories,
	List<RegionResponse> regions,
	List<JobConditionResponse> jobConditions,
	LocalDateTime createdAt,
	LocalDateTime closedAt,
	boolean isMine,
	boolean favorited,
	PostWriterResponse writer,
	PostContactResponse contact,
	String jobRole,
	String employmentType,
	String salaryText,
	String workRegion,
	String careerText,
	String startDateText,
	String shiftWork,
	List<String> skills,
	List<String> certificates,
	List<PostAttachmentResponse> attachments
) {

	public static JobDetailResponse of(Post post, PostJob detail, List<String> skills, List<String> certificates,
		PostContents contents, boolean isMine, boolean favorited, PostWriterResponse writer,
		PostContactResponse contact) {
		return new JobDetailResponse(post.getPostId(), JobType.from(post.getPostType()), post.getTitle(),
			post.getContent(), post.getStatus(), contents.categories(), contents.regions(), contents.jobConditions(),
			post.getCreatedAt(), post.getClosedAt(), isMine, favorited, writer, contact,
			detail.getJobRole(), detail.getEmploymentType(), detail.getSalaryText(), detail.getWorkRegion(),
			detail.getCareerText(), detail.getStartDateText(), detail.getShiftWork(), skills, certificates,
			contents.attachments());
	}
}
