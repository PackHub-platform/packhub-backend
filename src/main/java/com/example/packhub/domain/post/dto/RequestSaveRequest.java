package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.company.entity.CertificationType;
import com.example.packhub.domain.filter.entity.ProductionCondition;
import com.example.packhub.domain.filter.entity.Region;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostRequest;
import com.example.packhub.domain.post.entity.PostType;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/**
 * 의뢰하기 등록·수정 요청 (피그마 5-3, 수정은 5-5 "수정하기"). 수정은 받은 값으로 전체를 바꾼다. 첨부자료 말고 모든 칸이 필수다 (디자이너 답, 2026-11-22).
 * 작성자·업체·담당자 연락처는 받지 않는다. 서버가 로그인 정보와 DB에서 정한다.
 * 파일은 먼저 파일 업로드 API로 올리고 여기에는 fileId만 담는다. 목록의 순서가 화면 표시 순서이고,
 * 사진·문서 구분은 업로드할 때 고른 용도(post-image, post-document)로 정한다.
 *
 * @param categoryIds     카테고리 소분류 ID 목록 (GET /api/v1/categories?domain=COMMON). 1개 이상, 중복은 한 번만 저장한다
 * @param isContactPublic "개인정보 공개" 토글. 끄면 상세에서 의뢰자 정보를 숨긴다
 * @param quantityUnit    수량 단위 (예: 매)
 * @param desiredPrice    희망 가격(원)
 * @param deliveryRegion  납품지역 글자칸. 지역 필터(regions)와 겹쳐 화면에서 없앨 예정이라 선택이다 (대표님 확인 중)
 * @param fileIds         첨부자료 (최대 10개). 없으면 빈 배열
 * @param regions         필터 4 납품 지역 권역 코드 (GET /api/v1/regions). 여러 개, 없으면 빈 배열
 * @param productionConditions 필터 3 이 의뢰에 필요한 제작·거래 조건 코드 (GET /api/v1/production-conditions). 여러 개, 없으면 빈 배열
 * @param certTypes       필터 5 이 의뢰에 필요한 인증 코드 (GET /api/v1/certification-types). 여러 개, 없으면 빈 배열
 */
public record RequestSaveRequest(
	@NotEmpty List<@NotNull Long> categoryIds,
	@NotBlank @Size(max = 100) String title,
	@NotBlank @Size(max = 1500) String content,
	@NotNull Boolean isContactPublic,

	@NotBlank @Size(max = 100) String item,
	@NotNull @Positive Integer quantity,
	@NotBlank @Size(max = 10) String quantityUnit,
	@NotNull @PositiveOrZero Long desiredPrice,

	@NotBlank @Size(max = 100) String packageType,
	@NotBlank @Size(max = 100) String contents,
	@NotBlank @Size(max = 100) String spec,
	@NotBlank @Size(max = 100) String materialThickness,
	@NotBlank @Size(max = 100) String printSpec,
	@NotBlank @Size(max = 200) String materialComposition,
	@NotBlank @Size(max = 50) String artworkProvided,
	@NotBlank @Size(max = 50) String existingSample,

	@NotNull @FutureOrPresent(groups = OnCreate.class) LocalDate desiredDeliveryDate,
	@NotNull @FutureOrPresent(groups = OnCreate.class) LocalDate deadlineDate,
	@Size(max = 100) String deliveryRegion,
	@NotBlank @Size(max = 100) String deliveryMethod,
	@NotBlank @Size(max = 100) String priceTerms,
	@NotBlank @Size(max = 100) String paymentTerms,

	@Size(max = 10) List<@NotNull Long> fileIds,

	List<@NotNull Region> regions,
	List<@NotNull ProductionCondition> productionConditions,
	List<@NotNull CertificationType> certTypes
) implements PostContentRequest {

	/**
	 * 등록할 때만 쓰는 검사 묶음. 날짜는 등록할 때만 "오늘부터"를 검사하고, 수정에서는 날짜를 바꿀 때만 서비스에서 검사한다
	 * (이미 지난 날짜를 그대로 두고 다른 칸만 고칠 수 있게)
	 */
	public interface OnCreate {
	}

	/** 첨부·필터 값을 보내지 않으면 빈 목록으로 본다. 납품지역 글자칸은 비어 있으면 저장하지 않는다 */
	public RequestSaveRequest {
		fileIds = fileIds == null ? List.of() : fileIds;
		regions = regions == null ? List.of() : regions;
		productionConditions = productionConditions == null ? List.of() : productionConditions;
		certTypes = certTypes == null ? List.of() : certTypes;
		deliveryRegion = (deliveryRegion == null || deliveryRegion.isBlank()) ? null : deliveryRegion.strip();
	}

	/** 공통 정보. 작성자·업체는 요청이 아니라 로그인 정보와 DB에서 받은 값으로 채운다 */
	public Post toPost(Long memberId, Long companyId) {
		return Post.builder()
			.memberId(memberId)
			.companyId(companyId)
			.postType(PostType.REQUEST)
			.title(title)
			.content(content)
			.isContactPublic(isContactPublic)
			.build();
	}

	/** 수정. 공통 정보를 바꾼다 (작성자·업체·상태는 그대로) */
	public void applyTo(Post post) {
		post.update(title, content, isContactPublic);
	}

	/** 의뢰 전용 정보. Post를 먼저 저장해서 받은 postId를 넣는다 */
	public PostRequest toPostRequest(Long postId) {
		return PostRequest.builder()
			.postId(postId)
			.item(item)
			.quantity(quantity)
			.quantityUnit(quantityUnit)
			.desiredPrice(desiredPrice)
			.packageType(packageType)
			.contents(contents)
			.spec(spec)
			.materialThickness(materialThickness)
			.printSpec(printSpec)
			.materialComposition(materialComposition)
			.artworkProvided(artworkProvided)
			.existingSample(existingSample)
			.desiredDeliveryDate(desiredDeliveryDate)
			.deadlineDate(deadlineDate)
			.deliveryRegion(deliveryRegion)
			.deliveryMethod(deliveryMethod)
			.priceTerms(priceTerms)
			.paymentTerms(paymentTerms)
			.build();
	}
}
