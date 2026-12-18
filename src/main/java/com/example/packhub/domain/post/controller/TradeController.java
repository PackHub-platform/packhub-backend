package com.example.packhub.domain.post.controller;

import com.example.packhub.domain.post.dto.PostCreateResponse;
import com.example.packhub.domain.post.dto.PostPageResponse;
import com.example.packhub.domain.post.dto.PostUpdateResponse;
import com.example.packhub.domain.post.dto.TradeDetailResponse;
import com.example.packhub.domain.post.dto.TradeSaveRequest;
import com.example.packhub.domain.post.dto.TradeSearchRequest;
import com.example.packhub.domain.post.dto.TradeSummaryResponse;
import com.example.packhub.domain.post.service.TradeService;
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

@Tag(name = "중고장터")
@RestController
@RequestMapping("/api/v1/trades")
@RequiredArgsConstructor
public class TradeController {

	private final TradeService tradeService;

	@Operation(summary = "중고장터 팔기·사기 등록 (7-3-a, 7-4-a)",
		description = "로그인한 회원이면 일반회원·기업회원 모두 등록할 수 있고, 등록하면 바로 게시(OPEN = 거래중)된다. "
			+ "tradeType으로 팔기(SELL)·사기(BUY)를 고른다. price는 팔기면 판매가격, 사기면 희망가격이다. "
			+ "첨부·필터 말고 모든 칸이 필수다. 카테고리는 중고거래 분류(GET /api/v1/categories?domain=TRADE)의 소분류로 1개 이상 보낸다. "
			+ "필터 3은 tradeConditions(GET /api/v1/trade-conditions), 필터 4는 regions다. 둘 다 여러 개, 비워도 된다. "
			+ "상품 사진은 post-image, 첨부자료는 post-document 용도로 먼저 올린 뒤 fileIds에 화면 순서대로 보낸다(최대 20개). "
			+ "업체를 등록한 회원이면 글에 업체가 붙는다.")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<PostCreateResponse> create(@CurrentMember Long memberId,
		@Valid @RequestBody TradeSaveRequest request) {
		return ApiResponse.ok(tradeService.create(memberId, request));
	}

	@Operation(summary = "중고장터 목록 조회 (7-1-a 판매, 7-1-b 구매)",
		description = "로그인 없이 조회할 수 있다. tradeType(SELL·BUY)은 필수다. 거래중(OPEN)과 판매완료(CLOSED)가 모두 나오고 status로 배지를 그린다. "
			+ "검색어는 제목에서 찾는다. categoryIds·regions·tradeConditions는 여러 개 보낼 수 있고, 같은 필터 안은 OR, 필터끼리는 AND다. "
			+ "regions에 NATIONWIDE가 있으면 지역 조건이 없다. 정렬은 LATEST(최신순)·PRICE_ASC(낮은 가격순)·PRICE_DESC(높은 가격순)다. "
			+ "thumbnailUrl은 첫 번째 상품 사진의 1시간 유효 주소이고 사진이 없으면 null이다.")
	@GetMapping
	public ApiResponse<PostPageResponse<TradeSummaryResponse>> search(
		@Parameter(hidden = true) @AuthenticationPrincipal LoginMember loginMember,
		@ParameterObject @Valid @ModelAttribute TradeSearchRequest request) {
		return ApiResponse.ok(tradeService.search(request, loginMember == null ? null : loginMember.memberId()));
	}

	@Operation(summary = "중고장터 상세 조회 (7-2-a)",
		description = "로그인 없이 조회할 수 있다. 판매완료된 글도 볼 수 있고, 숨김·삭제된 글이나 중고장터가 아닌 글 번호면 404다. "
			+ "업체가 없는 작성자(일반회원)는 writer의 companyId·name·industry가 null이다. "
			+ "개인정보 공개를 끈 글은 본인이 아니면 contact는 isPublic만 오고 name·phone·email·hours가 null이다. contact.hours는 글에 붙은 업체의 영업시간이고, 업체가 없는 글은 null이다. attachments는 attachType(IMAGE·DOCUMENT)으로 상품 사진과 첨부자료를 나눈다.")
	@GetMapping("/{postId}")
	public ApiResponse<TradeDetailResponse> getDetail(
		@Parameter(hidden = true) @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long postId) {
		return ApiResponse.ok(tradeService.getDetail(postId, loginMember == null ? null : loginMember.memberId()));
	}

	@Operation(summary = "중고장터 수정",
		description = "작성자만 수정할 수 있다. 등록과 같은 값을 모두 보내면 전체를 바꾸고, fileIds에서 뺀 첨부는 지워진다. "
			+ "tradeType은 등록할 때와 같아야 한다(다르면 400). 판매완료된 글은 수정할 수 없다(409). "
			+ "판매완료(마감)·재게시와 삭제는 /api/v1/posts/{postId}의 공통 API를 쓴다.")
	@PutMapping("/{postId}")
	public ApiResponse<PostUpdateResponse> update(@CurrentMember Long memberId, @PathVariable Long postId,
		@Valid @RequestBody TradeSaveRequest request) {
		return ApiResponse.ok(tradeService.update(memberId, postId, request));
	}
}
