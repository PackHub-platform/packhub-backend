package com.example.packhub.domain.verification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.verification.repository.VerificationCodeRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 발송용 메일 계정이 설정된 환경에서 이메일 인증번호를 메일로 보낸다.
 * 실제 Gmail에는 보내지 않도록 JavaMailSender를 가짜로 바꾼다.
 */
@SpringBootTest(properties = "spring.mail.username=packhub.sender@test.com")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class VerificationMailTest {

	private static final String EMAIL = "vm@test.com";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private VerificationCodeRepository verificationCodeRepository;

	@MockitoBean
	private JavaMailSender mailSender;

	@AfterEach
	void cleanUp() {
		verificationCodeRepository.deleteAllInBatch();
	}

	@Test
	void 메일_계정이_있으면_이메일_인증번호를_메일로_보낸다() throws Exception {
		String code = JsonPath.read(send("email", "email", EMAIL)
			.andExpect(status().isOk())
			.andReturn().getResponse().getContentAsString(), "$.data.code");

		ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mailSender).send(captor.capture());
		SimpleMailMessage message = captor.getValue();
		assertThat(message.getTo()).containsExactly(EMAIL);
		assertThat(message.getFrom()).isEqualTo("PackHub <packhub.sender@test.com>");
		assertThat(message.getSubject()).isEqualTo("[PackHub] 이메일 인증번호");
		assertThat(message.getText()).contains("[" + code + "]");
	}

	@Test
	void 휴대폰은_메일을_보내지_않는다() throws Exception {
		send("phone", "phone", "01098100001").andExpect(status().isOk());

		verify(mailSender, never()).send(any(SimpleMailMessage.class));
	}

	@Test
	void 메일_발송에_실패하면_503이고_인증번호_기록이_남지_않아_바로_다시_요청할_수_있다() throws Exception {
		doThrow(new MailSendException("SMTP 연결 실패")).when(mailSender).send(any(SimpleMailMessage.class));

		send("email", "email", EMAIL)
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("EMAIL_SEND_FAILED"));
		assertThat(verificationCodeRepository.count()).isZero();
	}

	private ResultActions send(String path, String field, String target) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/" + path + "-verifications")
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"%s\":\"%s\"}".formatted(field, target)));
	}
}
