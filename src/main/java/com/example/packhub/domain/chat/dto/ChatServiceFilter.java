package com.example.packhub.domain.chat.dto;

import com.example.packhub.domain.chat.entity.ChatContextType;
import com.example.packhub.domain.post.entity.PostType;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 채팅 목록 위의 서비스 버튼 (피그마 통합채팅 C01). "전체"는 값을 보내지 않는다.
 * 구인·구직은 "구인구직", 팔기·사기는 "중고장터" 하나로 묶는다.
 */
@Getter
@RequiredArgsConstructor
public enum ChatServiceFilter {
	/** 업체찾기: 업체 상세에서 시작한 방 */
	COMPANY(ChatContextType.COMPANY, List.of()),
	/** 의뢰하기 */
	REQUEST(ChatContextType.POST, List.of(PostType.REQUEST)),
	/** 외주찾기 */
	OUTSOURCING(ChatContextType.POST, List.of(PostType.OUTSOURCING)),
	/** 구인구직 */
	JOB(ChatContextType.POST, List.of(PostType.JOB_OFFER, PostType.JOB_SEEK)),
	/** 중고장터 */
	TRADE(ChatContextType.POST, List.of(PostType.TRADE_SELL, PostType.TRADE_BUY));

	private final ChatContextType contextType;

	/** 이 버튼에 들어가는 글 종류. 업체찾기는 글이 아니라 비어 있다 */
	private final List<PostType> postTypes;
}
