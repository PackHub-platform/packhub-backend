package com.example.packhub.domain.member;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.member.repository.RefreshTokenRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 비밀번호 변경 (10-5 계정 관리).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PasswordChangeApiTest {

	private static final String EMAIL = "pwchange@test.com";
	private static final String OLD_PASSWORD = "oldPass123!";
	private static final String NEW_PASSWORD = "newPass456@";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@BeforeEach
	void setUp() {
		memberRepository.save(Member.signUp(EMAIL, passwordEncoder.encode(OLD_PASSWORD), "김변경", "01097400001",
			MemberType.GENERAL));
	}

	@AfterEach
	void cleanUp() {
		refreshTokenRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	@Test
	void 현재_비밀번호가_맞으면_바뀌고_모든_기기가_로그아웃된다() throws Exception {
		String login = login(OLD_PASSWORD).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		String access = JsonPath.read(login, "$.data.accessToken");
		String refresh = JsonPath.read(login, "$.data.refreshToken");

		change(access, OLD_PASSWORD, NEW_PASSWORD, NEW_PASSWORD).andExpect(status().isOk());

		login(OLD_PASSWORD).andExpect(status().isUnauthorized());
		login(NEW_PASSWORD).andExpect(status().isOk());
		// 지금 기기의 Refresh Token도 폐기되어 다시 로그인해야 한다
		mockMvc.perform(post("/api/v1/auth/reissue").contentType(MediaType.APPLICATION_JSON)
				.content("{\"refreshToken\": \"" + refresh + "\"}"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void 현재_비밀번호가_틀리면_400이고_바뀌지_않는다() throws Exception {
		String access = accessToken();

		change(access, "wrongPass1!", NEW_PASSWORD, NEW_PASSWORD)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("CURRENT_PASSWORD_MISMATCH"));
		login(OLD_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void 확인_칸이_다르거나_현재와_같거나_규칙에_안_맞으면_400이다() throws Exception {
		String access = accessToken();

		change(access, OLD_PASSWORD, NEW_PASSWORD, "different1!")
			.andExpect(jsonPath("$.error.code").value("PASSWORD_CONFIRM_MISMATCH"));
		change(access, OLD_PASSWORD, OLD_PASSWORD, OLD_PASSWORD)
			.andExpect(jsonPath("$.error.code").value("SAME_AS_CURRENT_PASSWORD"));
		change(access, OLD_PASSWORD, "onlyletters", "onlyletters")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
		login(OLD_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void 로그인하지_않으면_401이다() throws Exception {
		mockMvc.perform(put("/api/v1/members/me/password").contentType(MediaType.APPLICATION_JSON)
				.content(body(OLD_PASSWORD, NEW_PASSWORD, NEW_PASSWORD)))
			.andExpect(status().isUnauthorized());
	}

	private String accessToken() throws Exception {
		return JsonPath.read(login(OLD_PASSWORD).andReturn().getResponse().getContentAsString(), "$.data.accessToken");
	}

	private ResultActions change(String access, String current, String next, String confirm) throws Exception {
		return mockMvc.perform(put("/api/v1/members/me/password").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON).content(body(current, next, confirm)));
	}

	private static String body(String current, String next, String confirm) {
		return "{\"currentPassword\": \"" + current + "\", \"newPassword\": \"" + next
			+ "\", \"newPasswordConfirm\": \"" + confirm + "\"}";
	}

	private ResultActions login(String password) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\": \"" + EMAIL + "\", \"password\": \"" + password + "\"}"));
	}
}
