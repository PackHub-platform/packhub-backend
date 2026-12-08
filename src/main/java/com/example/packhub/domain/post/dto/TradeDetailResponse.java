package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.filter.dto.RegionResponse;
import com.example.packhub.domain.filter.dto.TradeConditionResponse;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostStatus;
import com.example.packhub.domain.post.entity.PostTrade;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 중고장터 상세 (피그마 7-2-a 팔기 상세, 사기 상세도 같은 모양). 수정 화면도 이 응답으로 불러온다.
 *
 * @param tradeType       SELL(팔기) 또는 BUY(사기)
 * @param tradeConditions 중고거래 필터 3 상품상태·거래조건. 고른 순서대로다
 * @param writer          작성자. 업체를 등록한 회원이면 업체 정보(제목 아래 업체명 링크), 아니면 companyId·name·industry가 null
 * @param contact         판매자(구매자) 정보. 작성자의 현재 회원정보에서 읽는다
 * @param attachments     상품 사진(IMAGE)과 첨부자료(DOCUMENT). attachType으로 나눠 그린다
 */
public record TradeDetailResponse(
	Long postId,
	TradeType tradeType,
	String title,
	String content,
	PostStatus status,
	List<PostCategoryResponse> categories,
	List<RegionResponse> regions,
	List<TradeConditionResponse> tradeConditions,
	LocalDateTime createdAt,
	LocalDateTime closedAt,
	boolean isMine,
	boolean favorited,
	PostWriterResponse writer,
	PostContactResponse contact,
	Long price,
	String quantity,
	String itemCondition,
	String tradeRegion,
	String tradeTerms,
	String inspection,
	String shippingTerms,
	String tradeMethod,
	List<PostAttachmentResponse> attachments
) {

	public static TradeDetailResponse of(Post post, PostTrade detail, PostContents contents, boolean isMine,
		boolean favorited, PostWriterResponse writer, PostContactResponse contact) {
		return new TradeDetailResponse(post.getPostId(), TradeType.from(post.getPostType()), post.getTitle(),
			post.getContent(), post.getStatus(), contents.categories(), contents.regions(), contents.tradeConditions(),
			post.getCreatedAt(), post.getClosedAt(), isMine, favorited, writer, contact,
			detail.getPrice(), detail.getQuantity(), detail.getItemCondition(), detail.getTradeRegion(),
			detail.getTradeTerms(), detail.getInspection(), detail.getShippingTerms(), detail.getTradeMethod(),
			contents.attachments());
	}
}
