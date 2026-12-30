package com.example.packhub.domain.chat.controller;

import com.example.packhub.domain.chat.dto.ChatMessageListResponse;
import com.example.packhub.domain.chat.dto.ChatMessageResponse;
import com.example.packhub.domain.chat.dto.ChatMessageSendRequest;
import com.example.packhub.domain.chat.dto.ChatRoomDetailResponse;
import com.example.packhub.domain.chat.dto.ChatRoomOpenRequest;
import com.example.packhub.domain.chat.dto.ChatRoomOpenResponse;
import com.example.packhub.domain.chat.dto.ChatRoomSettingsRequest;
import com.example.packhub.domain.chat.dto.ChatRoomSettingsResponse;
import com.example.packhub.domain.chat.dto.ChatRoomSummaryResponse;
import com.example.packhub.domain.chat.dto.ChatServiceFilter;
import com.example.packhub.domain.chat.dto.ChatUnreadCountResponse;
import com.example.packhub.domain.chat.service.ChatMessageService;
import com.example.packhub.domain.chat.service.ChatRoomService;
import com.example.packhub.domain.post.dto.PostPageResponse;
import com.example.packhub.global.common.ApiResponse;
import com.example.packhub.global.security.CurrentMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "채팅")
@Validated
@RestController
@RequestMapping("/api/v1/chat-rooms")
@RequiredArgsConstructor
public class ChatRoomController {

	private final ChatRoomService chatRoomService;
	private final ChatMessageService chatMessageService;

	@Operation(summary = "채팅하기 (12-3)",
		description = "게시글 상세에서는 postId만, 업체 상세에서는 companyId만 보낸다. "
			+ "같은 대상에 전에 만든 방이 있으면 그 방 번호를 주고 created는 false다. 새 방이면 created가 true이고 "
			+ "\"대화가 시작되었습니다.\" 안내 메시지(SYSTEM)가 하나 들어 있다. 마감된 글에도 시작할 수 있다. "
			+ "내 글·내 업체면 400 CHAT_WITH_SELF_NOT_ALLOWED, 숨김·삭제된 글은 404 POST_NOT_FOUND, 업체는 404 COMPANY_NOT_FOUND다.")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ChatRoomOpenResponse> open(@CurrentMember Long memberId,
		@RequestBody ChatRoomOpenRequest request) {
		return ApiResponse.ok(chatRoomService.open(memberId, request));
	}

	@Operation(summary = "내 채팅방 목록 (12-1)",
		description = "마지막 메시지가 최근인 방부터 나온다. keyword는 글 제목·상대 이름·상대 업체명에서 찾는다(대화 검색). "
			+ "service를 보내면 그 서비스에서 시작한 방만 나온다(전체는 보내지 않음, keyword와 같이 쓸 수 있음). "
			+ "unreadCount는 내가 안 읽은 메시지 수다. 목록의 안 읽은 수를 새로 고치려면 이 API를 주기적으로 다시 부른다. "
			+ "opponent.name은 상대가 업체를 등록했으면 업체명, 아니면 회원 이름이다. "
			+ "opponent.phone·email은 상대가 \"내 정보 공개\"를 켰을 때만 나온다.")
	@GetMapping
	public ApiResponse<PostPageResponse<ChatRoomSummaryResponse>> getMyRooms(@CurrentMember Long memberId,
		@Parameter(description = "대화 검색어") @RequestParam(required = false) String keyword,
		@Parameter(description = "서비스: COMPANY(업체찾기), REQUEST(의뢰하기), OUTSOURCING(외주찾기), JOB(구인구직), TRADE(중고장터)")
		@RequestParam(required = false) ChatServiceFilter service,
		@Parameter(description = "페이지, 1부터") @RequestParam(defaultValue = "1") @Min(1) int page,
		@Parameter(description = "한 페이지 개수, 최대 50") @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return ApiResponse.ok(chatRoomService.getMyRooms(memberId, keyword, service, page, size));
	}

	@Operation(summary = "안 읽은 대화방 수 (12-1)",
		description = "안 읽은 메시지가 하나라도 있는 내 대화방 수다(메시지 수가 아니다). 목록의 페이지·검색·서비스와 상관없이 전체를 센다. "
			+ "채팅 제목 옆 \"읽지 않음 N\"과 헤더 채팅 아이콘에 쓴다. 새로 고치려면 주기적으로 다시 부른다.")
	@GetMapping("/unread-count")
	public ApiResponse<ChatUnreadCountResponse> getUnreadCount(@CurrentMember Long memberId) {
		return ApiResponse.ok(chatRoomService.getUnreadCount(memberId));
	}

	@Operation(summary = "채팅방 머리글과 내 설정 (12-2)",
		description = "대화 상대·시작한 글이나 업체·내 설정을 준다. opponentLastReadMessageId 이하 번호의 내 메시지는 \"읽음\"이다. "
			+ "내가 참여하지 않은 방은 404 CHAT_ROOM_NOT_FOUND다.")
	@GetMapping("/{chatRoomId}")
	public ApiResponse<ChatRoomDetailResponse> getRoom(@CurrentMember Long memberId, @PathVariable Long chatRoomId) {
		return ApiResponse.ok(chatRoomService.getRoom(memberId, chatRoomId));
	}

	@Operation(summary = "채팅방 설정 변경 (12-2)",
		description = "내 정보 공개(isInfoPublic)·이 채팅방 알림(notificationEnabled) 중 바꿀 값만 보낸다. 보내지 않은 값은 그대로다. "
			+ "알림 기능은 아직 없어 notificationEnabled는 값만 저장한다.")
	@PatchMapping("/{chatRoomId}/settings")
	public ApiResponse<ChatRoomSettingsResponse> changeSettings(@CurrentMember Long memberId,
		@PathVariable Long chatRoomId, @RequestBody ChatRoomSettingsRequest request) {
		return ApiResponse.ok(chatRoomService.changeSettings(memberId, chatRoomId, request));
	}

	@Operation(summary = "메시지 목록·새 메시지 받기 (12-4, 폴링)",
		description = "항상 오래된 것부터 준다. 방에 처음 들어오면 after·before 없이 불러 최근 메시지를 받는다. "
			+ "그다음 마지막으로 받은 chatMessageId를 after로 2~3초마다 보내면 그 뒤에 온 새 메시지만 온다(없으면 빈 배열). "
			+ "위로 스크롤할 땐 가장 위 메시지 번호를 before로 보낸다. hasMore가 true면 같은 방향으로 더 있다. "
			+ "받은 메시지까지 내가 읽은 것으로 바뀐다. opponentLastReadMessageId 이하 번호의 내 메시지는 \"읽음\"이다. "
			+ "파일 메시지의 file.url은 1시간 동안만 열리는 주소다. 나중에 웹소켓으로 바꿔도 메시지 모양은 같다.")
	@GetMapping("/{chatRoomId}/messages")
	public ApiResponse<ChatMessageListResponse> getMessages(@CurrentMember Long memberId,
		@PathVariable Long chatRoomId,
		@Parameter(description = "이 번호 뒤의 새 메시지 (폴링)") @RequestParam(required = false) Long after,
		@Parameter(description = "이 번호 앞의 지난 메시지 (위로 스크롤)") @RequestParam(required = false) Long before,
		@Parameter(description = "최대 개수, 최대 100") @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(chatMessageService.getMessages(memberId, chatRoomId, after, before, size));
	}

	@Operation(summary = "메시지 보내기 (12-4)",
		description = "글자는 content만(최대 1000자), 파일은 fileId만 보낸다. 둘 다 보내거나 둘 다 비우면 400 INVALID_INPUT이다. "
			+ "파일은 먼저 purpose=CHAT_FILE로 올린다(PDF·JPG·PNG, 최대 10MB). 응답은 보낸 메시지이고, 폴링으로 받는 메시지와 모양이 같다. "
			+ "응답 번호를 폴링의 after로 쓰지 않는다(그사이 상대가 보낸 메시지를 건너뛴다). 같은 메시지가 폴링으로 다시 오면 chatMessageId로 중복을 거른다. "
			+ "웹소켓으로 바꾼 뒤에도 보내기는 이 API를 그대로 쓴다.")
	@PostMapping("/{chatRoomId}/messages")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ChatMessageResponse> send(@CurrentMember Long memberId, @PathVariable Long chatRoomId,
		@Valid @RequestBody ChatMessageSendRequest request) {
		return ApiResponse.ok(chatMessageService.send(memberId, chatRoomId, request));
	}
}
