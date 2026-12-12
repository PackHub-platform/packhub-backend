package com.example.packhub.domain.post.controller;

import com.example.packhub.domain.post.dto.JobDetailResponse;
import com.example.packhub.domain.post.dto.JobSaveRequest;
import com.example.packhub.domain.post.dto.JobSearchRequest;
import com.example.packhub.domain.post.dto.JobSummaryResponse;
import com.example.packhub.domain.post.dto.PostCreateResponse;
import com.example.packhub.domain.post.dto.PostPageResponse;
import com.example.packhub.domain.post.dto.PostUpdateResponse;
import com.example.packhub.domain.post.service.JobService;
import com.example.packhub.global.common.ApiResponse;
import com.example.packhub.global.security.CurrentMember;
import com.example.packhub.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "구인구직")
@RestController
@RequestMapping("/api/v1/jobs")
@RequiredArgsConstructor
public class JobController {

	private final JobService jobService;

	@Operation(summary = "구인구직 등록 (6-5 구인글, 6-4 구직공고)",
		description = "jobType으로 구인(OFFER)·구직(SEEK)을 고르고, 등록하면 바로 게시(OPEN)된다. "
			+ "구인은 업체를 등록한 기업회원만(아니면 403), 구직은 로그인한 회원이면 누구나 쓸 수 있다. 구인 글에는 업체가 붙는다. "
			+ "첨부·필터·skills·certificates 말고 모든 칸이 필수다. 카테고리는 직무 분류(GET /api/v1/categories?domain=JOB)의 소분류로 1개 이상 보낸다. "
			+ "필터 3은 jobConditions(GET /api/v1/job-conditions), 필터 4는 regions다. 둘 다 여러 개, 비워도 된다. "
			+ "skills(필요기술·보유기술)와 certificates(자격 및 교육)는 입력 칸 한 줄씩 순서대로 보낸다(각 최대 10줄). "
			+ "사진은 post-image, 이력서 등 첨부는 post-document 용도로 먼저 올린 뒤 fileIds에 화면 순서대로 보낸다(최대 20개).")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<PostCreateResponse> create(@CurrentMember Long memberId,
		@Valid @RequestBody JobSaveRequest request) {
		return ApiResponse.ok(jobService.create(memberId, request));
	}

	@Operation(summary = "구인구직 목록 조회 (6-1-a, 6-1-b)",
		description = "로그인 없이 조회할 수 있다. jobType(OFFER·SEEK)은 필수이고 게시 중(OPEN)인 글만 나온다. 정렬은 최신순이다. "
			+ "검색어는 제목이나 업체명(구인 글)에서 찾는다. categoryIds·regions·jobConditions는 여러 개 보낼 수 있고, 같은 필터 안은 OR, 필터끼리는 AND다. "
			+ "regions에 NATIONWIDE가 있으면 지역 조건이 없다. 구직 글은 companyId·companyName·companyLogoUrl이 null이다. "
			+ "companyLogoUrl은 1시간 동안만 열리는 업체 로고 조회용 주소이고, 로고가 없는 업체도 null이다. "
			+ "skills는 필요기술(구인)·보유기술(구직)을 입력한 순서대로 준다.")
	@GetMapping
	public ApiResponse<PostPageResponse<JobSummaryResponse>> search(
		@Parameter(hidden = true) @AuthenticationPrincipal LoginMember loginMember,
		@ParameterObject @Valid @ModelAttribute JobSearchRequest request) {
		return ApiResponse.ok(jobService.search(request, loginMember == null ? null : loginMember.memberId()));
	}

	@Operation(summary = "구인구직 상세 조회 (6-3 구인글, 6-2 구직공고)",
		description = "로그인 없이 조회할 수 있다. 마감된 글도 볼 수 있고, 숨김·삭제된 글이나 구인구직이 아닌 글 번호면 404다. "
			+ "구직 글은 writer의 companyId·name·industry가 null이다. "
			+ "개인정보 공개를 끈 글은 본인이 아니면 contact는 isPublic만 오고 name·phone·email·hours가 null이다. contact.hours는 글에 붙은 업체의 영업시간이고, 업체가 없는 글은 null이다. attachments는 attachType(IMAGE·DOCUMENT)으로 나눈다.")
	@GetMapping("/{postId}")
	public ApiResponse<JobDetailResponse> getDetail(
		@Parameter(hidden = true) @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long postId) {
		return ApiResponse.ok(jobService.getDetail(postId, loginMember == null ? null : loginMember.memberId()));
	}

	@Operation(summary = "구인구직 수정",
		description = "작성자만 수정할 수 있다. 등록과 같은 값을 모두 보내면 전체를 바꾸고, 보내지 않은 기술·자격·첨부는 지워진다. "
			+ "jobType은 등록할 때와 같아야 한다(다르면 400). 마감된 글은 수정할 수 없다(409). "
			+ "마감·재게시와 삭제는 /api/v1/posts/{postId}의 공통 API를 쓴다.")
	@PutMapping("/{postId}")
	public ApiResponse<PostUpdateResponse> update(@CurrentMember Long memberId, @PathVariable Long postId,
		@Valid @RequestBody JobSaveRequest request) {
		return ApiResponse.ok(jobService.update(memberId, postId, request));
	}
}
