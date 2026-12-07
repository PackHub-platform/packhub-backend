package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.category.entity.CategoryDomain;
import com.example.packhub.domain.filter.entity.JobCondition;
import com.example.packhub.domain.filter.entity.Region;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostJob;
import com.example.packhub.domain.post.entity.PostJobQualification;
import com.example.packhub.domain.post.entity.QualificationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * 구인구직 등록·수정 요청 (피그마 6-5 구인글 등록, 6-4 구직공고 등록). 두 화면은 칸 이름만 다르다
 * (구인 "직무·고용·급여·지역" ↔ 구직 "희망직무·고용형태·희망금액·희망지역").
 * 수정은 받은 값으로 전체를 바꾼다. 첨부·필터·기술·자격 말고 모든 칸이 필수다.
 *
 * @param jobType         OFFER(구인) 또는 SEEK(구직). 수정할 때는 등록할 때와 같아야 한다
 * @param categoryIds     직무 분류 소분류 ID 목록 (GET /api/v1/categories?domain=JOB). 1개 이상
 * @param content         상세정보
 * @param isContactPublic "개인정보 공개" 토글. 끄면 상세에서 담당자(구직자) 정보를 숨긴다
 * @param jobRole         직무 / 희망직무 (예: 그라비아 인쇄)
 * @param employmentType  고용 / 고용형태 (예: 정규직)
 * @param salaryText      급여 / 희망금액 (예: 연봉 4,500만 원 이상)
 * @param workRegion      지역 / 희망지역 (예: 파주 · 고양 · 김포)
 * @param careerText      경력 (예: 7년, 신입)
 * @param startDateText   출근일자 (예: 즉시 가능)
 * @param shiftWork       교대근무 (예: 협의 가능)
 * @param skills          필요기술 / 보유기술. 입력 칸 한 줄이 하나이고 입력한 순서대로 저장한다. 없으면 빈 배열
 * @param certificates    자격 및 교육. skills와 같다
 * @param fileIds         사진(post-image)과 첨부(post-document, 이력서 등). 최대 20개. 없으면 빈 배열
 * @param regions         필터 4 지역 권역 코드. 여러 개, 없으면 빈 배열
 * @param jobConditions   구인구직 필터 3 추가조건 코드 (GET /api/v1/job-conditions). 여러 개, 없으면 빈 배열
 */
public record JobSaveRequest(
	@NotNull JobType jobType,
	@NotEmpty List<@NotNull Long> categoryIds,
	@NotBlank @Size(max = 100) String title,
	@NotBlank @Size(max = 1500) String content,
	@NotNull Boolean isContactPublic,

	@NotBlank @Size(max = 100) String jobRole,
	@NotBlank @Size(max = 50) String employmentType,
	@NotBlank @Size(max = 100) String salaryText,
	@NotBlank @Size(max = 100) String workRegion,
	@NotBlank @Size(max = 50) String careerText,
	@NotBlank @Size(max = 50) String startDateText,
	@NotBlank @Size(max = 50) String shiftWork,

	@Size(max = 10) List<@NotBlank @Size(max = 200) String> skills,
	@Size(max = 10) List<@NotBlank @Size(max = 200) String> certificates,

	@Size(max = 20) List<@NotNull Long> fileIds,

	List<@NotNull Region> regions,
	List<@NotNull JobCondition> jobConditions
) implements PostContentRequest {

	/** 기술·자격·첨부·필터 값을 보내지 않으면 빈 목록으로 본다 */
	public JobSaveRequest {
		skills = skills == null ? List.of() : skills;
		certificates = certificates == null ? List.of() : certificates;
		fileIds = fileIds == null ? List.of() : fileIds;
		regions = regions == null ? List.of() : regions;
		jobConditions = jobConditions == null ? List.of() : jobConditions;
	}

	/** 구인구직은 직무 분류 목록에서 고른다 */
	@Override
	public CategoryDomain categoryDomain() {
		return CategoryDomain.JOB;
	}

	/** 공통 정보. 작성자는 로그인 정보로 채우고, 구인이면 작성자의 업체를 붙인다 (구직은 null) */
	public Post toPost(Long memberId, Long companyId) {
		return Post.builder()
			.memberId(memberId)
			.companyId(companyId)
			.postType(jobType.getPostType())
			.title(title)
			.content(content)
			.isContactPublic(isContactPublic)
			.build();
	}

	/** 수정. 공통 정보를 바꾼다 (작성자·업체·종류·상태는 그대로) */
	public void applyTo(Post post) {
		post.update(title, content, isContactPublic);
	}

	/** 구인구직 전용 정보. Post를 먼저 저장해서 받은 postId를 넣는다 */
	public PostJob toPostJob(Long postId) {
		return PostJob.builder()
			.postId(postId)
			.jobRole(jobRole)
			.employmentType(employmentType)
			.salaryText(salaryText)
			.workRegion(workRegion)
			.careerText(careerText)
			.startDateText(startDateText)
			.shiftWork(shiftWork)
			.build();
	}

	/** 기술·자격 행. 종류마다 입력한 순서대로 1부터 번호를 매긴다 */
	public List<PostJobQualification> toQualifications(Long postId) {
		return Stream.concat(rows(postId, QualificationType.SKILL, skills),
			rows(postId, QualificationType.CERTIFICATE, certificates)).toList();
	}

	private static Stream<PostJobQualification> rows(Long postId, QualificationType type, List<String> contents) {
		return IntStream.range(0, contents.size())
			.mapToObj(i -> PostJobQualification.of(postId, type, contents.get(i).strip(), i + 1));
	}
}
