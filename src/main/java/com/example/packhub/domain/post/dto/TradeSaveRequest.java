package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.category.entity.CategoryDomain;
import com.example.packhub.domain.filter.entity.Region;
import com.example.packhub.domain.filter.entity.TradeCondition;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostTrade;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 중고장터 팔기·사기 등록·수정 요청 (피그마 7-3-a 팔기 등록, 7-4-a 구매 등록). 두 화면은 가격 칸 이름(판매가격·희망가격)만 다르다.
 * 수정은 받은 값으로 전체를 바꾼다. 첨부·필터 말고 모든 칸이 필수다 (피그마 "거래조건 *").
 *
 * @param tradeType       SELL(팔기) 또는 BUY(사기). 수정할 때는 등록할 때와 같아야 한다
 * @param categoryIds     중고거래 분류 소분류 ID 목록 (GET /api/v1/categories?domain=TRADE). 1개 이상
 * @param content         상세정보
 * @param isContactPublic "개인정보 공개" 토글. 끄면 상세에서 판매자 정보를 숨긴다
 * @param price           팔기는 판매가격, 사기는 희망가격(원). 무료나눔은 0
 * @param quantity        수량 (예: 1대)
 * @param itemCondition   품질 (예: 정상 작동 · 사용감 있음)
 * @param tradeRegion     거래지역 (예: 경기 파주시)
 * @param tradeTerms      거래조건 (예: 부가세 별도 · 합의 가능)
 * @param inspection      제품확인 (예: 현장 방문 및 시운전 가능)
 * @param shippingTerms   운송조건 (예: 구매자 부담)
 * @param tradeMethod     거래방식 (예: 직거래 · 화물운송)
 * @param fileIds         상품 사진(post-image)과 첨부자료(post-document). 사진 10장 + 문서를 받으려고 최대 20개. 없으면 빈 배열
 * @param regions         필터 4 지역 권역 코드. 여러 개, 없으면 빈 배열
 * @param tradeConditions 중고거래 필터 3 상품상태·거래조건 코드 (GET /api/v1/trade-conditions). 여러 개, 없으면 빈 배열
 */
public record TradeSaveRequest(
	@NotNull TradeType tradeType,
	@NotEmpty List<@NotNull Long> categoryIds,
	@NotBlank @Size(max = 100) String title,
	@NotBlank @Size(max = 1500) String content,
	@NotNull Boolean isContactPublic,

	@NotNull @PositiveOrZero Long price,
	@NotBlank @Size(max = 50) String quantity,
	@NotBlank @Size(max = 100) String itemCondition,
	@NotBlank @Size(max = 100) String tradeRegion,
	@NotBlank @Size(max = 200) String tradeTerms,
	@NotBlank @Size(max = 200) String inspection,
	@NotBlank @Size(max = 200) String shippingTerms,
	@NotBlank @Size(max = 100) String tradeMethod,

	@Size(max = 20) List<@NotNull Long> fileIds,

	List<@NotNull Region> regions,
	List<@NotNull TradeCondition> tradeConditions
) implements PostContentRequest {

	/** 첨부·필터 값을 보내지 않으면 빈 목록으로 본다 */
	public TradeSaveRequest {
		fileIds = fileIds == null ? List.of() : fileIds;
		regions = regions == null ? List.of() : regions;
		tradeConditions = tradeConditions == null ? List.of() : tradeConditions;
	}

	/** 중고장터는 중고거래 전용 분류 목록에서 고른다 */
	@Override
	public CategoryDomain categoryDomain() {
		return CategoryDomain.TRADE;
	}

	/**
	 * 공통 정보. 작성자는 로그인 정보로, 업체는 업체를 등록한 회원이면 그 업체로 채운다 (일반회원은 null)
	 */
	public Post toPost(Long memberId, Long companyId) {
		return Post.builder()
			.memberId(memberId)
			.companyId(companyId)
			.postType(tradeType.getPostType())
			.title(title)
			.content(content)
			.isContactPublic(isContactPublic)
			.build();
	}

	/** 수정. 공통 정보를 바꾼다 (작성자·업체·종류·상태는 그대로) */
	public void applyTo(Post post) {
		post.update(title, content, isContactPublic);
	}

	/** 중고장터 전용 정보. Post를 먼저 저장해서 받은 postId를 넣는다 */
	public PostTrade toPostTrade(Long postId) {
		return PostTrade.builder()
			.postId(postId)
			.price(price)
			.quantity(quantity)
			.itemCondition(itemCondition)
			.tradeRegion(tradeRegion)
			.tradeTerms(tradeTerms)
			.inspection(inspection)
			.shippingTerms(shippingTerms)
			.tradeMethod(tradeMethod)
			.build();
	}
}
