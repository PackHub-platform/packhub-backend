package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.company.dto.CertificationTypeResponse;
import com.example.packhub.domain.filter.dto.ProductionConditionResponse;
import com.example.packhub.domain.filter.dto.RegionResponse;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostRequest;
import com.example.packhub.domain.post.entity.PostStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 의뢰 상세 (피그마 5-2, 내 글이면 5-5). 수정 화면도 이 응답으로 불러온다.
 * 의뢰 칸들은 등록 요청(RequestSaveRequest)과 같은 이름으로 한 층에 둔다.
 *
 * @param categories 고른 소분류와 그 대분류. 등록할 때 보낸 순서대로다
 * @param regions    필터 4 납품 지역 권역. 고른 순서대로다
 * @param productionConditions 필터 3 필요한 제작·거래 조건. 고른 순서대로다
 * @param certifications 필터 5 필요한 인증. 고른 순서대로다
 * @param isMine  로그인한 회원이 쓴 글이면 true (수정·삭제 버튼 표시)
 * @param favorited 로그인한 회원이 관심으로 저장했으면 true. 로그인하지 않았으면 false
 * @param writer  작성 업체 (업체 등록 정보)
 * @param contact 의뢰자 정보. 작성자의 현재 회원정보에서 읽는다
 */
public record RequestDetailResponse(
	Long postId,
	String title,
	String content,
	PostStatus status,
	List<PostCategoryResponse> categories,
	List<RegionResponse> regions,
	List<ProductionConditionResponse> productionConditions,
	List<CertificationTypeResponse> certifications,
	LocalDateTime createdAt,
	LocalDateTime closedAt,
	boolean isMine,
	boolean favorited,
	PostWriterResponse writer,
	PostContactResponse contact,
	String item,
	Integer quantity,
	String quantityUnit,
	Long desiredPrice,
	String packageType,
	String contents,
	String spec,
	String materialThickness,
	String printSpec,
	String materialComposition,
	String artworkProvided,
	String existingSample,
	LocalDate desiredDeliveryDate,
	LocalDate deadlineDate,
	String deliveryRegion,
	String deliveryMethod,
	String priceTerms,
	String paymentTerms,
	List<PostAttachmentResponse> attachments
) {

	public static RequestDetailResponse of(Post post, PostRequest detail, PostContents contents, boolean isMine,
		boolean favorited, PostWriterResponse writer, PostContactResponse contact) {
		return new RequestDetailResponse(post.getPostId(), post.getTitle(), post.getContent(), post.getStatus(),
			contents.categories(), contents.regions(), contents.productionConditions(), contents.certifications(),
			post.getCreatedAt(), post.getClosedAt(), isMine, favorited, writer, contact,
			detail.getItem(), detail.getQuantity(), detail.getQuantityUnit(), detail.getDesiredPrice(),
			detail.getPackageType(), detail.getContents(), detail.getSpec(), detail.getMaterialThickness(),
			detail.getPrintSpec(), detail.getMaterialComposition(), detail.getArtworkProvided(),
			detail.getExistingSample(), detail.getDesiredDeliveryDate(), detail.getDeadlineDate(),
			detail.getDeliveryRegion(), detail.getDeliveryMethod(), detail.getPriceTerms(), detail.getPaymentTerms(),
			contents.attachments());
	}
}
