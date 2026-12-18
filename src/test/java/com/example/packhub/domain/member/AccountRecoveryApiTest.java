package com.example.packhub.domain.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.member.repository.RefreshTokenRepository;
import com.example.packhub.domain.verification.entity.VerificationChannel;
import com.example.packhub.domain.verification.entity.VerificationPurpose;
import com.example.packhub.domain.verification.repository.VerificationCodeRepository;
import com.example.packhub.domain.verification.service.VerificationCodeSender;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 아이디 찾기·비밀번호 재설정 (2-2). 테스트는 local 프로필이라 아이디 찾기는 발송 응답에 인증번호(code)가 들어온다.
 * 비밀번호 재설정은 응답에 넣지 않으므로, 실제로 보내는 곳(VerificationCodeSender)에 넘긴 번호를 붙잡아 쓴다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AccountRecoveryApiTest {

	private static final String EMAIL = "recover@test.com";
	private static final String PHONE = "01097200001";
	private static final String OLD_PASSWORD = "oldPass123!";
	private static final String NEW_PASSWORD = "newPass456@";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private VerificationCodeRepository verificationCodeRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@MockitoSpyBean
	private VerificationCodeSender sender;

	@BeforeEach
	void setUp() {
		memberRepository.save(Member.signUp(EMAIL, passwordEncoder.encode(OLD_PASSWORD), "김복구", PHONE,
			MemberType.COMPANY));
	}

	@AfterEach
	void cleanUp() {
		verificationCodeRepository.deleteAllInBatch();
		refreshTokenRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	// ---------- 아이디 찾기 ----------

	@Test
	void 가입한_휴대폰으로_인증하면_로그인_이메일이_나오고_같은_번호는_다시_못_쓴다() throws Exception {
		String code = sendAndGetCode("/api/v1/auth/find-id/phone-verifications", "phone", PHONE);

		confirm("/api/v1/auth/find-id/phone-verifications/confirm", "phone", PHONE, code)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.found").value(true))
			.andExpect(jsonPath("$.data.email").value(EMAIL))
			.andExpect(jsonPath("$.data.memberType").value("COMPANY"))
			.andExpect(jsonPath("$.data.joinedAt").exists());
		// 인증을 마친 번호로 다시 확인하면 남이 같은 번호로 이메일을 볼 수 있어서 막는다
		confirm("/api/v1/auth/find-id/phone-verifications/confirm", "phone", PHONE, code)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VERIFICATION_ALREADY_USED"));
	}

	@Test
	void 가입하지_않은_번호도_인증은_되고_결과는_계정_없음이다() throws Exception {
		String phone = "01097200099";
		String code = sendAndGetCode("/api/v1/auth/find-id/phone-verifications", "phone", phone);

		confirm("/api/v1/auth/find-id/phone-verifications/confirm", "phone", phone, code)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.found").value(false))
			.andExpect(jsonPath("$.data.email").value(nullValue()));
	}

	@Test
	void 인증번호가_틀리면_400이다() throws Exception {
		String code = sendAndGetCode("/api/v1/auth/find-id/phone-verifications", "phone", PHONE);
		String wrong = code.equals("000000") ? "111111" : "000000";

		confirm("/api/v1/auth/find-id/phone-verifications/confirm", "phone", PHONE, wrong)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VERIFICATION_CODE_MISMATCH"));
	}

	@Test
	void 가입용으로_받은_인증번호로는_아이디를_찾을_수_없다() throws Exception {
		String phone = "01097200098";
		String signupCode = sendAndGetCode("/api/v1/auth/phone-verifications", "phone", phone);

		confirm("/api/v1/auth/find-id/phone-verifications/confirm", "phone", phone, signupCode)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("VERIFICATION_NOT_FOUND"));
	}

	// ---------- 비밀번호 재설정 ----------

	@Test
	void 이메일로_인증하고_토큰으로_비밀번호를_바꾸면_새_비밀번호로만_로그인되고_모든_기기가_로그아웃된다() throws Exception {
		String oldRefresh = JsonPath.read(login(OLD_PASSWORD).andExpect(status().isOk())
			.andReturn().getResponse().getContentAsString(), "$.data.refreshToken");

		String token = issueResetToken();
		reset(token, NEW_PASSWORD, NEW_PASSWORD)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.email").value(EMAIL));

		login(OLD_PASSWORD).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("LOGIN_FAILED"));
		login(NEW_PASSWORD).andExpect(status().isOk());
		mockMvc.perform(post("/api/v1/auth/reissue").contentType(MediaType.APPLICATION_JSON)
				.content("{\"refreshToken\": \"" + oldRefresh + "\"}"))
			.andExpect(status().isUnauthorized());
		// 토큰은 한 번만 쓴다
		reset(token, "another789#", "another789#")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_PASSWORD_RESET_TOKEN"));
	}

	@Test
	void 인증을_두_번_해서_받은_토큰은_비밀번호를_바꾸면_둘_다_못_쓴다() throws Exception {
		String first = issueResetToken();
		jdbcTemplate.update("UPDATE VerificationCode SET createdAt = DATE_SUB(createdAt, INTERVAL 2 MINUTE)");
		String second = issueResetToken();

		reset(second, NEW_PASSWORD, NEW_PASSWORD).andExpect(status().isOk());
		reset(first, "another789#", "another789#")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_PASSWORD_RESET_TOKEN"));
	}

	@Test
	void 인증_응답에는_변경할_계정과_10분_뒤_만료_시각이_있다() throws Exception {
		String code = sendResetAndCaptureCode();

		confirm("/api/v1/auth/password-reset/email-verifications/confirm", "email", EMAIL, code)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.email").value(EMAIL))
			.andExpect(jsonPath("$.data.resetToken").exists())
			.andExpect(jsonPath("$.data.expiresAt").exists());
		// 토큰 원문은 저장하지 않는다
		assertThat(verificationCodeRepository.findAll().get(0).getResetTokenHash()).hasSize(64);
	}

	@Test
	void 가입하지_않은_이메일로는_재설정_인증번호를_보낼_수_없다() throws Exception {
		mockMvc.perform(post("/api/v1/auth/password-reset/email-verifications").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\": \"nobody@test.com\"}"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MEMBER_NOT_FOUND"));
	}

	@Test
	void 확인_칸이_다르면_400이고_토큰은_그대로_쓸_수_있다() throws Exception {
		String token = issueResetToken();

		reset(token, NEW_PASSWORD, "different1!")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("PASSWORD_CONFIRM_MISMATCH"));
		reset(token, NEW_PASSWORD, NEW_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void 비밀번호_규칙에_맞지_않으면_400이다() throws Exception {
		String token = issueResetToken();

		reset(token, "onlyletters", "onlyletters")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
	}

	@Test
	void 인증한_뒤_10분이_지났거나_없는_토큰이면_바꿀_수_없다() throws Exception {
		String token = issueResetToken();
		jdbcTemplate.update("UPDATE VerificationCode SET verifiedAt = DATE_SUB(verifiedAt, INTERVAL 11 MINUTE)");

		reset(token, NEW_PASSWORD, NEW_PASSWORD)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_PASSWORD_RESET_TOKEN"));
		reset("not-a-real-token", NEW_PASSWORD, NEW_PASSWORD)
			.andExpect(jsonPath("$.error.code").value("INVALID_PASSWORD_RESET_TOKEN"));
		login(OLD_PASSWORD).andExpect(status().isOk());
	}

	// ---------- 도우미 ----------

	private String issueResetToken() throws Exception {
		String code = sendResetAndCaptureCode();
		return JsonPath.read(confirm("/api/v1/auth/password-reset/email-verifications/confirm", "email", EMAIL, code)
			.andExpect(status().isOk())
			.andReturn().getResponse().getContentAsString(), "$.data.resetToken");
	}

	private String sendResetAndCaptureCode() throws Exception {
		mockMvc.perform(post("/api/v1/auth/password-reset/email-verifications").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\": \"" + EMAIL + "\"}"))
			.andExpect(status().isOk())
			// 재설정 인증번호는 dev·local에서도 응답에 넣지 않는다
			.andExpect(jsonPath("$.data.code").doesNotExist());
		ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
		verify(sender, atLeastOnce()).send(eq(VerificationChannel.EMAIL), eq(EMAIL), code.capture(),
			eq(VerificationPurpose.RESET_PASSWORD));
		return code.getValue();
	}

	private String sendAndGetCode(String path, String field, String target) throws Exception {
		return JsonPath.read(mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
				.content("{\"" + field + "\": \"" + target + "\"}"))
			.andExpect(status().isOk())
			.andReturn().getResponse().getContentAsString(), "$.data.code");
	}

	private ResultActions confirm(String path, String field, String target, String code) throws Exception {
		return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
			.content("{\"" + field + "\": \"" + target + "\", \"code\": \"" + code + "\"}"));
	}

	private ResultActions reset(String token, String password, String confirm) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/password-reset").contentType(MediaType.APPLICATION_JSON)
			.content("{\"resetToken\": \"" + token + "\", \"newPassword\": \"" + password
				+ "\", \"newPasswordConfirm\": \"" + confirm + "\"}"));
	}

	private ResultActions login(String password) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\": \"" + EMAIL + "\", \"password\": \"" + password + "\"}"));
	}
}
