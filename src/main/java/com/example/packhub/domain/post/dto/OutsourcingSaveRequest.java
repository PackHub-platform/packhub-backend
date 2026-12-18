package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.company.entity.CertificationType;
import com.example.packhub.domain.filter.entity.ProductionCondition;
import com.example.packhub.domain.filter.entity.Region;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostOutsourcing;
import com.example.packhub.domain.post.entity.PostType;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/**
 * 외주 등록·수정 요청 (피그마 8-3). 수정은 받은 값으로 전체를 바꾼다.
 * 의뢰와 같은 규칙으로 첨부자료·필터 3·4·5 말고 모든 칸이 필수다 (피그마 두 섹션 제목에 * 표시, 2026-12-07 결정).
 * 작성자·업체·담당자 연락처는 받지 않는다. 서버가 로그인 정보와 DB에서 정한다.
 *
 * @param categoryIds         카테고리 소분류 ID 목록 (GET /api/v1/categories?domain=COMMON). 1개 이상
 * @param content             상세정보
 * @param isContactPublic     "개인정보 공개" 토글. 끄면 상세에서 외주 담당자 정보를 숨긴다
 * @param desiredDeliveryDate 납기예정
 * @param workStartDate       작업예정
 * @param materialReadyDate   자재준비
 * @param materialOrigin      출고지
 * @param materialTransport   자재운송
 * @param productPickup       제품인수
 * @param workTarget          작업대상
 * @param requiredProcess     필요공정
 * @param grade1              1급지
 * @param grade2              2급지
 * @param fabricWidth         원단 목
 * @param workQuantity        작업물량
 * @param suppliedMaterial    지급자재
 * @param finishedForm        완성형태
 * @param unitPriceText       가공단가 (예: 협의)
 * @param fileIds             사진 및 첨부파일 (최대 10개). 없으면 빈 배열
 * @param regions             필터 4 지역 권역 코드. 여러 개, 없으면 빈 배열
 * @param productionConditions 필터 3 제작·거래 조건 코드. 여러 개, 없으면 빈 배열
 * @param certTypes           필터 5 인증 코드. 여러 개, 없으면 빈 배열
 */
public record OutsourcingSaveRequest(
	@NotEmpty List<@NotNull Long> categoryIds,
	@NotBlank @Size(max = 100) String title,
	@NotBlank @Size(max = 1500) String content,
	@NotNull Boolean isContactPublic,

	@NotNull @FutureOrPresent(groups = OnCreate.class) LocalDate desiredDeliveryDate,
	@NotNull @FutureOrPresent(groups = OnCreate.class) LocalDate workStartDate,
	@NotNull @FutureOrPresent(groups = OnCreate.class) LocalDate materialReadyDate,
	@NotBlank @Size(max = 100) String materialOrigin,
	@NotBlank @Size(max = 100) String materialTransport,
	@NotBlank @Size(max = 100) String productPickup,

	@NotBlank @Size(max = 100) String workTarget,
	@NotBlank @Size(max = 100) String requiredProcess,
	@NotBlank @Size(max = 100) String grade1,
	@NotBlank @Size(max = 100) String grade2,
	@NotBlank @Size(max = 50) String fabricWidth,
	@NotBlank @Size(max = 100) String workQuantity,
	@NotBlank @Size(max = 200) String suppliedMaterial,
	@NotBlank @Size(max = 100) String finishedForm,
	@NotBlank @Size(max = 100) String unitPriceText,

	@Size(max = 10) List<@NotNull Long> fileIds,

	List<@NotNull Region> regions,
	List<@NotNull ProductionCondition> productionConditions,
	List<@NotNull CertificationType> certTypes
) implements PostContentRequest {

	/**
	 * 등록할 때만 쓰는 검사 묶음. 날짜는 등록할 때만 "오늘부터"를 검사하고, 수정에서는 바꾼 날짜만 서비스에서 검사한다 (의뢰와 같음)
	 */
	public interface OnCreate {
	}

	/** 첨부·필터 값을 보내지 않으면 빈 목록으로 본다 */
	public OutsourcingSaveRequest {
		fileIds = fileIds == null ? List.of() : fileIds;
		regions = regions == null ? List.of() : regions;
		productionConditions = productionConditions == null ? List.of() : productionConditions;
		certTypes = certTypes == null ? List.of() : certTypes;
	}

	/** 공통 정보. 작성자·업체는 요청이 아니라 로그인 정보와 DB에서 받은 값으로 채운다 */
	public Post toPost(Long memberId, Long companyId) {
		return Post.builder()
			.memberId(memberId)
			.companyId(companyId)
			.postType(PostType.OUTSOURCING)
			.title(title)
			.content(content)
			.isContactPublic(isContactPublic)
			.build();
	}

	/** 수정. 공통 정보를 바꾼다 (작성자·업체·상태는 그대로) */
	public void applyTo(Post post) {
		post.update(title, content, isContactPublic);
	}

	/** 외주 전용 정보. Post를 먼저 저장해서 받은 postId를 넣는다 */
	public PostOutsourcing toPostOutsourcing(Long postId) {
		return PostOutsourcing.builder()
			.postId(postId)
			.workTarget(workTarget)
			.requiredProcess(requiredProcess)
			.grade1(grade1)
			.grade2(grade2)
			.fabricWidth(fabricWidth)
			.workQuantity(workQuantity)
			.suppliedMaterial(suppliedMaterial)
			.finishedForm(finishedForm)
			.unitPriceText(unitPriceText)
			.desiredDeliveryDate(desiredDeliveryDate)
			.workStartDate(workStartDate)
			.materialReadyDate(materialReadyDate)
			.materialOrigin(materialOrigin)
			.materialTransport(materialTransport)
			.productPickup(productPickup)
			.build();
	}
}
