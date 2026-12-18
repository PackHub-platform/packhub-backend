package com.example.packhub.domain.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.post.dto.PostReference;
import com.example.packhub.domain.post.entity.Post;
import com.example.packhub.domain.post.entity.PostStatus;
import com.example.packhub.domain.post.entity.PostType;
import com.example.packhub.domain.post.entity.PostVisibility;
import com.example.packhub.domain.post.repository.PostRepository;
import com.example.packhub.domain.post.service.PostModerationService;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import com.example.packhub.global.security.jwt.JwtProvider;
import java.time.LocalDateTime;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 신고(14-1)·관리자(15-5, 15-7)가 호출하는 게시글 기능. 관리자 API는 대철이 만들고, 여기서는 메서드 동작과
 * 숨김이 작성자의 내 게시글 목록에 반영되는지를 본다. 게시판 목록·상세는 이미 visibility = VISIBLE인 글만 보여 준다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PostModerationServiceTest {

	@Autowired
	private PostModerationService postModerationService;

	@Autowired
	private PostRepository postRepository;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private JwtProvider jwtProvider;

	@Autowired
	private MockMvc mockMvc;

	private Long writerId;
	private Long postId;

	@BeforeEach
	void setUp() {
		writerId = memberRepository.save(Member.signUp("mod-post@test.com", "{noop}password", "작성자",
			"01095100001", MemberType.GENERAL)).getMemberId();
		postId = postRepository.save(Post.builder()
			.memberId(writerId).postType(PostType.TRADE_SELL)
			.title("중고 인쇄기").content("내용").isContactPublic(true).build()).getPostId();
	}

	@AfterEach
	void cleanUp() {
		postRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	@Test
	void 신고_대상을_찾으면_작성자와_글_정보를_돌려준다() {
		PostReference target = postModerationService.getReportTarget(postId);

		assertThat(target.postId()).isEqualTo(postId);
		assertThat(target.memberId()).isEqualTo(writerId);
		assertThat(target.postType()).isEqualTo(PostType.TRADE_SELL);
		assertThat(target.title()).isEqualTo("중고 인쇄기");
	}

	@Test
	void 숨긴_글이나_삭제된_글이나_없는_글은_신고할_수_없다() {
		Long deletedId = postRepository.save(Post.builder()
			.memberId(writerId).postType(PostType.TRADE_SELL)
			.title("삭제된 글").content("내용").isContactPublic(true).build()).getPostId();
		postModerationService.delete(deletedId);
		postModerationService.hide(postId);

		assertError(() -> postModerationService.getReportTarget(postId), ErrorCode.POST_NOT_FOUND);
		assertError(() -> postModerationService.getReportTarget(deletedId), ErrorCode.POST_NOT_FOUND);
		assertError(() -> postModerationService.getReportTarget(-1L), ErrorCode.POST_NOT_FOUND);
	}

	@Test
	void 숨기면_작성자의_내_게시글에는_HIDDEN으로_보인다() throws Exception {
		PostReference hidden = postModerationService.hide(postId);

		assertThat(hidden.visibility()).isEqualTo(PostVisibility.HIDDEN);
		mockMvc.perform(get("/api/v1/members/me/posts")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(writerId, "USER")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content[0].postId").value(postId))
			.andExpect(jsonPath("$.data.content[0].visibility").value("HIDDEN"));
		// 관리자 화면에서는 숨긴 글도 찾는다
		assertThat(postModerationService.getPost(postId).visibility()).isEqualTo(PostVisibility.HIDDEN);
	}

	@Test
	void 숨김을_해제하면_다시_보이고_작성자의_진행_상태는_그대로다() {
		postRepository.findById(postId).ifPresent(post -> {
			post.changeStatus(PostStatus.CLOSED, LocalDateTime.now());
			postRepository.save(post);
		});
		postModerationService.hide(postId);

		PostReference visible = postModerationService.unhide(postId);

		assertThat(visible.visibility()).isEqualTo(PostVisibility.VISIBLE);
		assertThat(visible.status()).isEqualTo(PostStatus.CLOSED);
	}

	@Test
	void 이미_그_노출_상태면_409다() {
		assertError(() -> postModerationService.unhide(postId), ErrorCode.INVALID_POST_VISIBILITY_TRANSITION);
		postModerationService.hide(postId);
		assertError(() -> postModerationService.hide(postId), ErrorCode.INVALID_POST_VISIBILITY_TRANSITION);
	}

	@Test
	void 삭제하면_삭제_표시만_하고_다시_삭제하거나_숨기면_404다() {
		postModerationService.delete(postId);

		assertThat(postRepository.findById(postId).orElseThrow().getDeletedAt()).isNotNull();
		assertError(() -> postModerationService.delete(postId), ErrorCode.POST_NOT_FOUND);
		assertError(() -> postModerationService.hide(postId), ErrorCode.POST_NOT_FOUND);
		assertError(() -> postModerationService.getPost(postId), ErrorCode.POST_NOT_FOUND);
	}

	private void assertError(ThrowingCallable call, ErrorCode errorCode) {
		assertThatThrownBy(call)
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo(errorCode);
	}
}
