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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "채팅", description = "실시간 받기는 웹소켓(STOMP)을 쓴다. "
	+ "① /api/v1/ws 에 연결하고 CONNECT 헤더에 Authorization: Bearer {Access Token}을 넣는다. "
	+ "② /user/queue/chat 하나만 구독하면 내 모든 방의 알림이 온다. "
	+ "③ type이 MESSAGE면 message에 새 메시지, READ면 opponentLastReadMessageId에 상대가 읽은 번호가 있다. "
	+ "보고 있는 방의 MESSAGE를 받거나 다시 연결했으면 메시지 목록을 after로 한 번 부른다(읽음 처리, 놓친 메시지 받기). "
	+ "보내기는 REST API를 쓴다. 토큰이 틀리거나 만료됐으면 ERROR(message 헤더에 UNAUTHORIZED·TOKEN_EXPIRED)가 오고, "
	+ "연결 중에 만료되면 종료 코드 4001로 끊긴다. 토큰을 새로 받아 다시 연결한다.")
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
			+ "내가 나갔던 방이면 다시 들어가고 예전 대화도 보인다(created는 false). "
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
			+ "unreadCount는 내가 안 읽은 메시지 수다. 웹소켓 MESSAGE를 받으면 다시 불러 목록을 새로 고친다. "
			+ "opponent.name은 상대가 업체를 등록했으면 업체명, 아니면 회원 이름이다. "
			+ "opponent.phone·email은 상대가 \"내 정보 공개\"를 켰을 때만 나온다. "
			+ "blocked가 true면 내가 상대를 차단한 방, opponent.left가 true면 상대가 나갔거나 탈퇴한 방이라 메시지를 보낼 수 없다. "
			+ "내가 나간 방은 나오지 않는다.")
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
			+ "채팅 제목 옆 \"읽지 않음 N\"과 헤더 채팅 아이콘에 쓴다. 웹소켓 MESSAGE를 받거나 메시지를 읽은 뒤 다시 부른다.")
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

	@Operation(summary = "차단하기 (12-2)",
		description = "이 대화방에서만 상대를 차단한다. 차단하는 동안 나와 상대 모두 메시지를 보낼 수 없고, 지난 대화는 그대로 보인다. "
			+ "상대에게는 차단한 사실을 알리지 않는다. 이미 차단했으면 그대로 200이다. 참여하지 않은 방은 404 CHAT_ROOM_NOT_FOUND다.")
	@PutMapping("/{chatRoomId}/block")
	public ApiResponse<Void> block(@CurrentMember Long memberId, @PathVariable Long chatRoomId) {
		chatRoomService.block(memberId, chatRoomId);
		return ApiResponse.ok();
	}

	@Operation(summary = "차단 해제 (12-2)", description = "다시 메시지를 주고받을 수 있다. 차단하지 않은 방이어도 200이다.")
	@DeleteMapping("/{chatRoomId}/block")
	public ApiResponse<Void> unblock(@CurrentMember Long memberId, @PathVariable Long chatRoomId) {
		chatRoomService.unblock(memberId, chatRoomId);
		return ApiResponse.ok();
	}

	@Operation(summary = "채팅방 나가기 (12-2)",
		description = "내 목록과 안 읽은 대화방 수에서 빠지고, 이 방의 다른 API는 404 CHAT_ROOM_NOT_FOUND가 된다. "
			+ "상대에게는 방과 대화가 남고 \"참여자가 대화방을 나갔습니다.\" 안내(SYSTEM)가 보이며, 상대는 더 보낼 수 없다. "
			+ "내 정보 공개는 꺼진다. 내가 시작한 방은 같은 글·업체에서 채팅하기를 다시 누르면 돌아온다.")
	@PostMapping("/{chatRoomId}/leave")
	public ApiResponse<Void> leave(@CurrentMember Long memberId, @PathVariable Long chatRoomId) {
		chatRoomService.leave(memberId, chatRoomId);
		return ApiResponse.ok();
	}

	@Operation(summary = "메시지 목록·새 메시지 받기 (12-4)",
		description = "항상 오래된 것부터 준다. 방에 처음 들어오면 after·before 없이 불러 최근 메시지를 받는다. "
			+ "보고 있는 방의 웹소켓 MESSAGE를 받거나 다시 연결했을 때, 이 API로 마지막에 받은 chatMessageId를 after로 보내면 그 뒤 메시지만 온다(없으면 빈 배열). "
			+ "웹소켓으로 받은 번호는 after로 쓰지 않고, 같은 메시지는 chatMessageId로 중복을 거른다. 웹소켓이 없으면 2~3초마다 불러도 된다. "
			+ "위로 스크롤할 땐 가장 위 메시지 번호를 before로 보낸다. hasMore가 true면 같은 방향으로 더 있다. "
			+ "받은 메시지까지 내가 읽은 것으로 바뀐다. opponentLastReadMessageId 이하 번호의 내 메시지는 \"읽음\"이다. "
			+ "파일 메시지의 file.url은 1시간 동안만 열리는 주소다. 읽음 위치가 바뀌면 상대에게 웹소켓 READ가 간다.")
	@GetMapping("/{chatRoomId}/messages")
	public ApiResponse<ChatMessageListResponse> getMessages(@CurrentMember Long memberId,
		@PathVariable Long chatRoomId,
		@Parameter(description = "이 번호 뒤의 새 메시지") @RequestParam(required = false) Long after,
		@Parameter(description = "이 번호 앞의 지난 메시지 (위로 스크롤)") @RequestParam(required = false) Long before,
		@Parameter(description = "최대 개수, 최대 100") @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(chatMessageService.getMessages(memberId, chatRoomId, after, before, size));
	}

	@Operation(summary = "메시지 보내기 (12-4)",
		description = "글자는 content만(최대 1000자), 파일은 fileId만 보낸다. 둘 다 보내거나 둘 다 비우면 400 INVALID_INPUT이다. "
			+ "파일은 먼저 purpose=CHAT_FILE로 올린다(PDF·JPG·PNG, 최대 10MB). 응답은 보낸 메시지이고, 목록·웹소켓으로 받는 메시지와 모양이 같다. "
			+ "응답 번호를 목록의 after로 쓰지 않는다(그사이 상대가 보낸 메시지를 건너뛴다). 같은 메시지가 목록이나 웹소켓으로 다시 오면 chatMessageId로 중복을 거른다. "
			+ "보낼 수 없는 방은 409다: 상대가 나갔거나 탈퇴함 CHAT_OPPONENT_LEFT, 내가 차단함 CHAT_OPPONENT_BLOCKED, "
			+ "그 밖에 보낼 수 없음 CHAT_SEND_NOT_ALLOWED. "
			+ "보내기는 웹소켓이 아니라 이 API를 쓴다.")
	@PostMapping("/{chatRoomId}/messages")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ChatMessageResponse> send(@CurrentMember Long memberId, @PathVariable Long chatRoomId,
		@Valid @RequestBody ChatMessageSendRequest request) {
		return ApiResponse.ok(chatMessageService.send(memberId, chatRoomId, request));
	}
}
