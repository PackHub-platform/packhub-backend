package com.example.packhub.domain.chat.service;

import com.example.packhub.domain.chat.dto.ChatOpponentResponse;
import com.example.packhub.domain.chat.dto.ChatRoomDetailResponse;
import com.example.packhub.domain.chat.dto.ChatRoomOpenRequest;
import com.example.packhub.domain.chat.dto.ChatRoomOpenResponse;
import com.example.packhub.domain.chat.dto.ChatRoomSettingsRequest;
import com.example.packhub.domain.chat.dto.ChatRoomSettingsResponse;
import com.example.packhub.domain.chat.dto.ChatRoomSummaryResponse;
import com.example.packhub.domain.chat.dto.ChatServiceFilter;
import com.example.packhub.domain.chat.dto.ChatUnreadCountResponse;
import com.example.packhub.domain.chat.entity.ChatMessage;
import com.example.packhub.domain.chat.entity.ChatParticipant;
import com.example.packhub.domain.chat.entity.ChatRoom;
import com.example.packhub.domain.chat.repository.ChatMessageRepository;
import com.example.packhub.domain.chat.repository.ChatParticipantRepository;
import com.example.packhub.domain.chat.repository.ChatRoomRepository;
import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.company.entity.CompanyVisibility;
import com.example.packhub.domain.company.repository.CompanyRepository;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.post.dto.PostPageResponse;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostVisibility;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.domain.post.service.PostContentService;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 채팅방 만들기·목록·머리글·설정 (12-1, 12-2, 12-3).
 * 방 하나에 두 명이 참여한다: 채팅하기를 누른 회원(inquirer)과 글 작성자 또는 업체 주인.
 * 참여하지 않은 방은 있어도 404 CHAT_ROOM_NOT_FOUND로 숨긴다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatRoomService {

	static final String STARTED_MESSAGE = "대화가 시작되었습니다.";

	private final ChatRoomRepository chatRoomRepository;
	private final ChatParticipantRepository chatParticipantRepository;
	private final ChatMessageRepository chatMessageRepository;
	private final PostRepository postRepository;
	private final CompanyRepository companyRepository;
	private final MemberRepository memberRepository;

	/**
	 * 채팅하기. 같은 대상에 전에 만든 방이 있으면 그 방을 다시 열고, 없으면 새로 만든다.
	 * 새 방에는 "대화가 시작되었습니다." 안내 메시지가 하나 들어간다.
	 *
	 * <p>postId·companyId 중 하나만 보내지 않으면 400 INVALID_INPUT, 숨김·삭제된 글은 404 POST_NOT_FOUND,
	 * 숨김·삭제된 업체는 404 COMPANY_NOT_FOUND, 내 글·내 업체면 400 CHAT_WITH_SELF_NOT_ALLOWED
	 */
	@Transactional
	public ChatRoomOpenResponse open(Long memberId, ChatRoomOpenRequest request) {
		if (!request.hasOneTarget()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
		Long ownerId;
		Optional<ChatRoom> existing;
		if (request.postId() != null) {
			Post post = postRepository.findById(request.postId())
				.filter(found -> found.getDeletedAt() == null && found.getVisibility() == PostVisibility.VISIBLE)
				.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
			ownerId = post.getMemberId();
			existing = chatRoomRepository.findByPostIdAndInquirerId(post.getPostId(), memberId);
		} else {
			Company company = companyRepository
				.findByCompanyIdAndVisibilityAndDeletedAtIsNull(request.companyId(), CompanyVisibility.VISIBLE)
				.orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_NOT_FOUND));
			ownerId = company.getMemberId();
			existing = chatRoomRepository.findByCompanyIdAndInquirerId(company.getCompanyId(), memberId);
		}
		if (ownerId.equals(memberId)) {
			throw new BusinessException(ErrorCode.CHAT_WITH_SELF_NOT_ALLOWED);
		}
		if (existing.isPresent()) {
			return new ChatRoomOpenResponse(existing.get().getChatRoomId(), false);
		}

		ChatRoom room = saveRoom(request.postId() != null ? ChatRoom.forPost(request.postId(), memberId)
			: ChatRoom.forCompany(request.companyId(), memberId));
		chatParticipantRepository.saveAll(List.of(ChatParticipant.join(room.getChatRoomId(), memberId),
			ChatParticipant.join(room.getChatRoomId(), ownerId)));
		ChatMessage started = chatMessageRepository.save(ChatMessage.system(room.getChatRoomId(), STARTED_MESSAGE));
		room.recordMessage(started.getCreatedAt(), STARTED_MESSAGE);
		return new ChatRoomOpenResponse(room.getChatRoomId(), true);
	}

	/**
	 * 내 채팅방 목록. 마지막 메시지가 최근인 방부터. 검색어는 글 제목·상대 이름·상대 업체명에서 찾는다.
	 * service가 null이면 전체, 아니면 그 서비스에서 시작한 방만 준다.
	 */
	public PostPageResponse<ChatRoomSummaryResponse> getMyRooms(Long memberId, String keyword,
		ChatServiceFilter service, int page, int size) {
		Page<ChatRoom> rooms = chatRoomRepository.findMyRooms(memberId, PostContentService.likePattern(keyword),
			service == null ? null : service.getContextType(), service == null ? List.of() : service.getPostTypes(),
			PageRequest.of(page - 1, size));
		Map<Long, ChatRoomSummaryResponse> summaries = summarize(memberId, rooms.getContent());
		return PostPageResponse.of(rooms.map(room -> summaries.get(room.getChatRoomId())));
	}

	/** 안 읽은 메시지가 있는 내 대화방 수. 목록의 페이지·검색·서비스 거르기와 상관없이 전체를 센다 */
	public ChatUnreadCountResponse getUnreadCount(Long memberId) {
		return new ChatUnreadCountResponse(chatParticipantRepository.countUnreadRooms(memberId));
	}

	/** 채팅방 머리글(상대·대상)과 내 설정, 상대가 읽은 위치 */
	public ChatRoomDetailResponse getRoom(Long memberId, Long chatRoomId) {
		ChatParticipant me = getParticipant(chatRoomId, memberId);
		ChatRoom room = chatRoomRepository.findById(chatRoomId)
			.orElseThrow(() -> new BusinessException(ErrorCode.CHAT_ROOM_NOT_FOUND));
		return new ChatRoomDetailResponse(summarize(memberId, List.of(room)).get(chatRoomId),
			ChatRoomSettingsResponse.from(me), opponentLastReadMessageId(chatRoomId, memberId));
	}

	/** 채팅방 설정 (내 정보 공개, 이 채팅방 알림). 내 설정만 바뀌고 상대 설정은 그대로다 */
	@Transactional
	public ChatRoomSettingsResponse changeSettings(Long memberId, Long chatRoomId, ChatRoomSettingsRequest request) {
		ChatParticipant me = getParticipant(chatRoomId, memberId);
		me.changeSettings(request.isInfoPublic(), request.notificationEnabled());
		return ChatRoomSettingsResponse.from(me);
	}

	/** 이 방에 참여 중인 나. 없는 방이거나 내가 참여하지 않은 방이면 404 CHAT_ROOM_NOT_FOUND */
	ChatParticipant getParticipant(Long chatRoomId, Long memberId) {
		return chatParticipantRepository.findByChatRoomIdAndMemberIdAndLeftAtIsNull(chatRoomId, memberId)
			.orElseThrow(() -> new BusinessException(ErrorCode.CHAT_ROOM_NOT_FOUND));
	}

	Long opponentLastReadMessageId(Long chatRoomId, Long memberId) {
		return chatParticipantRepository.findByChatRoomId(chatRoomId).stream()
			.filter(participant -> !participant.getMemberId().equals(memberId))
			.map(ChatParticipant::getLastReadMessageId)
			.filter(Objects::nonNull)
			.findFirst()
			.orElse(null);
	}

	/** 같은 대상에 동시에 두 번 눌려 UNIQUE에 걸리면 409. 다시 부르면 먼저 만든 방이 열린다 */
	private ChatRoom saveRoom(ChatRoom room) {
		try {
			return chatRoomRepository.saveAndFlush(room);
		} catch (DataIntegrityViolationException e) {
			throw new BusinessException(ErrorCode.CHAT_ROOM_CONFLICT);
		}
	}

	/**
	 * 방 여러 개의 목록 한 줄을 한 번에 만든다. 방마다 따로 찾지 않고
	 * 참여자·회원·업체·글·안 읽은 수를 각각 한 번씩만 조회한다.
	 */
	private Map<Long, ChatRoomSummaryResponse> summarize(Long memberId, List<ChatRoom> rooms) {
		if (rooms.isEmpty()) {
			return Map.of();
		}
		List<Long> roomIds = rooms.stream().map(ChatRoom::getChatRoomId).toList();
		Map<Long, ChatParticipant> opponents = chatParticipantRepository.findByChatRoomIdIn(roomIds).stream()
			.filter(participant -> !participant.getMemberId().equals(memberId))
			.collect(Collectors.toMap(ChatParticipant::getChatRoomId, Function.identity(), (a, b) -> a));
		List<Long> opponentIds = opponents.values().stream().map(ChatParticipant::getMemberId).distinct().toList();
		Map<Long, Member> members = memberRepository.findAllById(opponentIds).stream()
			.collect(Collectors.toMap(Member::getMemberId, Function.identity()));
		Map<Long, Company> opponentCompanies = opponentIds.isEmpty() ? Map.of()
			: chatParticipantRepository.findCompaniesOf(opponentIds).stream()
				.collect(Collectors.toMap(Company::getMemberId, Function.identity(), (a, b) -> a));
		Map<Long, Post> posts = postRepository.findAllById(rooms.stream().map(ChatRoom::getPostId)
				.filter(Objects::nonNull).distinct().toList()).stream()
			.collect(Collectors.toMap(Post::getPostId, Function.identity()));
		Map<Long, Company> contextCompanies = companyRepository.findAllById(rooms.stream()
				.map(ChatRoom::getCompanyId).filter(Objects::nonNull).distinct().toList()).stream()
			.collect(Collectors.toMap(Company::getCompanyId, Function.identity()));
		Map<Long, Long> unread = chatMessageRepository.countUnread(memberId, roomIds).stream()
			.collect(Collectors.toMap(row -> (Long) row[0], row -> (Long) row[1]));

		return rooms.stream().collect(Collectors.toMap(ChatRoom::getChatRoomId, room -> {
			ChatParticipant opponent = opponents.get(room.getChatRoomId());
			ChatOpponentResponse opponentResponse = opponent == null || !members.containsKey(opponent.getMemberId())
				? null
				: ChatOpponentResponse.of(opponent, members.get(opponent.getMemberId()),
					opponentCompanies.get(opponent.getMemberId()));
			Post post = room.getPostId() == null ? null : posts.get(room.getPostId());
			Company contextCompany = room.getCompanyId() == null ? null : contextCompanies.get(room.getCompanyId());
			return new ChatRoomSummaryResponse(room.getChatRoomId(), room.getContextType(), room.getPostId(),
				post == null ? null : post.getPostType(),
				post == null || post.getDeletedAt() != null ? null : post.getTitle(),
				room.getCompanyId(), contextCompany == null ? null : contextCompany.getName(), opponentResponse,
				room.getLastMessagePreview(), room.getLastMessageAt(),
				unread.getOrDefault(room.getChatRoomId(), 0L));
		}));
	}
}
