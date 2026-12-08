package com.example.packhub.domain.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.member.dto.MemberStatusHistoryResponse;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberStatus;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.member.repository.MemberStatusHistoryRepository;
import com.example.packhub.domain.member.service.MemberModerationService;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import com.jayway.jsonpath.JsonPath;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 관리자(15-2·15-3·15-5)가 호출하는 회원 정지·해제. 관리자 API는 대철이 만들고, 여기서는 메서드 동작과
 * 정지가 로그인·토큰 재발급에 실제로 반영되는지를 본다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class MemberModerationServiceTest {

	private static final String PASSWORD = "Packhub!2026";
	private static final long ADMIN_ID = 999L;

	@Autowired
	private MemberModerationService memberModerationService;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private MemberStatusHistoryRepository memberStatusHistoryRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private MockMvc mockMvc;

	private Long memberId;

	@BeforeEach
	void setUp() {
		memberId = memberRepository.save(Member.signUp("mod@test.com", passwordEncoder.encode(PASSWORD), "테스트",
			"01095000001", MemberType.GENERAL)).getMemberId();
	}

	@AfterEach
	void cleanUp() {
		memberStatusHistoryRepository.deleteAllInBatch();
		jdbcTemplate.update("DELETE FROM RefreshToken");
		memberRepository.deleteAllInBatch();
	}

	@Test
	void 정지하면_상태가_바뀌고_사유와_처리한_관리자가_기록된다() {
		memberModerationService.suspend(memberId, ADMIN_ID, "  허위 게시글 반복 등록  ");

		assertThat(memberRepository.findById(memberId).orElseThrow().getStatus()).isEqualTo(MemberStatus.SUSPENDED);
		assertThat(memberModerationService.getStatusHistory(memberId))
			.singleElement()
			.satisfies(history -> {
				assertThat(history.fromStatus()).isEqualTo(MemberStatus.ACTIVE);
				assertThat(history.toStatus()).isEqualTo(MemberStatus.SUSPENDED);
				assertThat(history.reason()).isEqualTo("허위 게시글 반복 등록");
				assertThat(history.changedBy()).isEqualTo(ADMIN_ID);
				assertThat(history.changedAt()).isNotNull();
			});
	}

	@Test
	void 정지하면_로그인이_막히고_이미_받은_Refresh_Token으로도_재발급할_수_없다() throws Exception {
		String body = login().andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		String refreshToken = JsonPath.read(body, "$.data.refreshToken");

		memberModerationService.suspend(memberId, ADMIN_ID, "사유");

		login().andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("MEMBER_SUSPENDED"));
		mockMvc.perform(post("/api/v1/auth/reissue")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"refreshToken\":\"%s\"}".formatted(refreshToken)))
			.andExpect(status().isUnauthorized());
		assertThat(jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM RefreshToken WHERE memberId = ? AND revokedAt IS NULL", Long.class, memberId))
			.isZero();
	}

	@Test
	void 해제하면_다시_로그인할_수_있고_이력은_최근_것부터_나온다() throws Exception {
		memberModerationService.suspend(memberId, ADMIN_ID, "정지 사유");
		memberModerationService.activate(memberId, ADMIN_ID, "소명 확인");

		login().andExpect(status().isOk());
		assertThat(memberModerationService.getStatusHistory(memberId))
			.extracting(MemberStatusHistoryResponse::reason)
			.containsExactly("소명 확인", "정지 사유");
	}

	@Test
	void 이미_정지했거나_정지_상태가_아닌_회원은_409다() {
		assertError(() -> memberModerationService.activate(memberId, ADMIN_ID, "사유"),
			ErrorCode.INVALID_MEMBER_STATUS_TRANSITION);
		memberModerationService.suspend(memberId, ADMIN_ID, "사유");
		assertError(() -> memberModerationService.suspend(memberId, ADMIN_ID, "사유"),
			ErrorCode.INVALID_MEMBER_STATUS_TRANSITION);
		assertThat(memberStatusHistoryRepository.count()).isOne();
	}

	@Test
	void 탈퇴한_회원은_정지할_수_없다() {
		jdbcTemplate.update("UPDATE Member SET status = 'WITHDRAWN' WHERE memberId = ?", memberId);

		assertError(() -> memberModerationService.suspend(memberId, ADMIN_ID, "사유"),
			ErrorCode.INVALID_MEMBER_STATUS_TRANSITION);
	}

	@Test
	void 사유가_비었거나_500자를_넘으면_400이고_없는_회원은_404다() {
		assertError(() -> memberModerationService.suspend(memberId, ADMIN_ID, " "), ErrorCode.INVALID_INPUT);
		assertError(() -> memberModerationService.suspend(memberId, ADMIN_ID, "가".repeat(501)),
			ErrorCode.INVALID_INPUT);
		assertError(() -> memberModerationService.suspend(-1L, ADMIN_ID, "사유"), ErrorCode.MEMBER_NOT_FOUND);
		assertError(() -> memberModerationService.getStatusHistory(-1L), ErrorCode.MEMBER_NOT_FOUND);
		assertThat(memberRepository.findById(memberId).orElseThrow().getStatus()).isEqualTo(MemberStatus.ACTIVE);
	}

	private ResultActions login() throws Exception {
		return mockMvc.perform(post("/api/v1/auth/login")
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"mod@test.com\",\"password\":\"%s\"}".formatted(PASSWORD)));
	}

	private void assertError(ThrowingCallable call, ErrorCode errorCode) {
		assertThatThrownBy(call)
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo(errorCode);
	}
}
