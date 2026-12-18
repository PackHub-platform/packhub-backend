package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.company.dto.CertificationTypeResponse;
import com.example.packhub.domain.filter.dto.ProductionConditionResponse;
import com.example.packhub.domain.filter.dto.RegionResponse;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostOutsourcing;
import com.example.packhub.domain.post.entity.PostStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 외주 상세 (피그마 8-2). 수정 화면도 이 응답으로 불러온다.
 * 의뢰 상세와 같은 공통 칸(카테고리·필터·작성 업체·담당자·첨부)에, 외주 칸을 등록 요청과 같은 이름으로 한 층에 둔다.
 *
 * @param isMine    로그인한 회원이 쓴 글이면 true (수정·삭제 버튼 표시)
 * @param favorited 로그인한 회원이 관심으로 저장했으면 true. 로그인하지 않았으면 false
 * @param writer    작성 업체 (업체 등록 정보). 상세 위쪽 업체명 링크
 * @param contact   외주 담당자. 작성자의 현재 회원정보에서 읽는다
 */
public record OutsourcingDetailResponse(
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
	LocalDate desiredDeliveryDate,
	LocalDate workStartDate,
	LocalDate materialReadyDate,
	String materialOrigin,
	String materialTransport,
	String productPickup,
	String workTarget,
	String requiredProcess,
	String grade1,
	String grade2,
	String fabricWidth,
	String workQuantity,
	String suppliedMaterial,
	String finishedForm,
	String unitPriceText,
	List<PostAttachmentResponse> attachments
) {

	public static OutsourcingDetailResponse of(Post post, PostOutsourcing detail, PostContents contents,
		boolean isMine, boolean favorited, PostWriterResponse writer, PostContactResponse contact) {
		return new OutsourcingDetailResponse(post.getPostId(), post.getTitle(), post.getContent(), post.getStatus(),
			contents.categories(), contents.regions(), contents.productionConditions(), contents.certifications(),
			post.getCreatedAt(), post.getClosedAt(), isMine, favorited, writer, contact,
			detail.getDesiredDeliveryDate(), detail.getWorkStartDate(), detail.getMaterialReadyDate(),
			detail.getMaterialOrigin(), detail.getMaterialTransport(), detail.getProductPickup(),
			detail.getWorkTarget(), detail.getRequiredProcess(), detail.getGrade1(), detail.getGrade2(),
			detail.getFabricWidth(), detail.getWorkQuantity(), detail.getSuppliedMaterial(), detail.getFinishedForm(),
			detail.getUnitPriceText(), contents.attachments());
	}
}
