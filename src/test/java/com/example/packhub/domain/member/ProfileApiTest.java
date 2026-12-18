package com.example.packhub.domain.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import com.example.packhub.domain.file.entity.File;
import com.example.packhub.domain.file.repository.FileRepository;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.repository.MemberProfileRepository;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.global.security.jwt.JwtProvider;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * 프로필 설정 (10-4). 요청이 실제로 커밋되므로 테스트마다 데이터를 직접 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ProfileApiTest.FakeS3Config.class})
class ProfileApiTest {

	/** 프로필 사진 조회 주소는 서명 계산만 하므로 AWS 키가 없는 PC에서도 돌도록 가짜 키를 쓴다 */
	@TestConfiguration(proxyBeanMethods = false)
	static class FakeS3Config {

		@Bean
		@Primary
		S3Presigner fakeS3Presigner() {
			return S3Presigner.builder()
				.region(software.amazon.awssdk.regions.Region.AP_NORTHEAST_2)
				.credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
				.build();
		}
	}

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private MemberProfileRepository memberProfileRepository;

	@Autowired
	private FileRepository fileRepository;

	@Autowired
	private JwtProvider jwtProvider;

	private Long member;
	private Long other;

	@BeforeEach
	void setUp() {
		member = memberRepository.save(Member.signUp("profile@test.com", "{noop}password", "김건형", "01097300001",
			MemberType.GENERAL)).getMemberId();
		other = memberRepository.save(Member.signUp("profile-other@test.com", "{noop}password", "박남", "01097300002",
			MemberType.COMPANY)).getMemberId();
	}

	@AfterEach
	void cleanUp() {
		memberProfileRepository.deleteAllInBatch();
		fileRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	@Test
	void 저장한_적_없으면_이름만_있고_나머지는_비어_있고_비공개다() throws Exception {
		profile(member)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.memberId").value(member))
			.andExpect(jsonPath("$.data.name").value("김건형"))
			.andExpect(jsonPath("$.data.nickname").value(nullValue()))
			.andExpect(jsonPath("$.data.region").value(nullValue()))
			.andExpect(jsonPath("$.data.profileImage").value(nullValue()))
			.andExpect(jsonPath("$.data.isNamePublic").value(false))
			.andExpect(jsonPath("$.data.isRegionPublic").value(false));
	}

	@Test
	void 저장하면_모든_칸이_바뀌고_이름은_내_정보에도_바뀐다() throws Exception {
		Long image = saveFile(member, "profile-image");
		String key = fileRepository.findById(image).orElseThrow().getStorageKey();

		save(member, """
			{"name": " 김건형2 ", "nickname": " 포장러버 ", "region": "경기 파주시", "profileImageFileId": %d,
			 "isNamePublic": false, "isRegionPublic": true}
			""".formatted(image))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.name").value("김건형2"))
			.andExpect(jsonPath("$.data.nickname").value("포장러버"))
			.andExpect(jsonPath("$.data.region").value("경기 파주시"))
			.andExpect(jsonPath("$.data.profileImage.fileId").value(image))
			.andExpect(jsonPath("$.data.profileImage.url").value(containsString(key)))
			.andExpect(jsonPath("$.data.isRegionPublic").value(true));

		profile(member).andExpect(jsonPath("$.data.nickname").value("포장러버"));
		mockMvc.perform(get("/api/v1/members/me").header(HttpHeaders.AUTHORIZATION, bearer(member)))
			.andExpect(jsonPath("$.data.name").value("김건형2"));
	}

	@Test
	void 비운_칸은_지우고_공개_여부를_안_보내면_비공개다() throws Exception {
		Long image = saveFile(member, "profile-image");
		save(member, """
			{"name": "김건형", "nickname": "포장러버", "region": "경기", "profileImageFileId": %d,
			 "isNamePublic": true, "isRegionPublic": true}
			""".formatted(image)).andExpect(status().isOk());

		save(member, "{\"name\": \"김건형\", \"nickname\": \"  \"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.nickname").value(nullValue()))
			.andExpect(jsonPath("$.data.region").value(nullValue()))
			.andExpect(jsonPath("$.data.profileImage").value(nullValue()))
			.andExpect(jsonPath("$.data.isNamePublic").value(false))
			.andExpect(jsonPath("$.data.isRegionPublic").value(false));
	}

	@Test
	void 사진은_내가_profile_image로_올린_파일만_된다() throws Exception {
		Long othersImage = saveFile(other, "profile-image");
		Long postImage = saveFile(member, "post-image");

		save(member, "{\"name\": \"김건형\", \"profileImageFileId\": " + othersImage + "}")
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("FILE_ACCESS_DENIED"));
		save(member, "{\"name\": \"김건형\", \"profileImageFileId\": " + postImage + "}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("FILE_PURPOSE_MISMATCH"));
		save(member, "{\"name\": \"김건형\", \"profileImageFileId\": 999999}")
			.andExpect(status().isNotFound());
	}

	@Test
	void 이름이_비었거나_글자_수를_넘으면_400이다() throws Exception {
		save(member, "{\"name\": \" \"}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
		save(member, "{\"name\": \"김건형\", \"nickname\": \"" + "가".repeat(31) + "\"}")
			.andExpect(status().isBadRequest());
		profile(member).andExpect(jsonPath("$.data.name").value("김건형"));
	}

	@Test
	void 처음_저장을_동시에_두_번_보내도_둘_다_성공하고_행은_하나다() throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(2);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<Integer>> results = new ArrayList<>();
		for (String nickname : List.of("첫번째", "두번째")) {
			results.add(pool.submit(() -> {
				start.await();
				return save(member, "{\"name\": \"김건형\", \"nickname\": \"" + nickname + "\"}")
					.andReturn().getResponse().getStatus();
			}));
		}
		start.countDown();
		for (Future<Integer> result : results) {
			assertThat(result.get()).isEqualTo(200);
		}
		pool.shutdown();
		assertThat(memberProfileRepository.count()).isEqualTo(1);
	}

	@Test
	void 기업회원도_쓸_수_있고_로그인하지_않으면_401이다() throws Exception {
		save(other, "{\"name\": \"박남\", \"nickname\": \"기업\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.nickname").value("기업"));
		mockMvc.perform(get("/api/v1/members/me/profile")).andExpect(status().isUnauthorized());
	}

	private ResultActions profile(long memberId) throws Exception {
		return mockMvc.perform(get("/api/v1/members/me/profile").header(HttpHeaders.AUTHORIZATION, bearer(memberId)));
	}

	private ResultActions save(long memberId, String body) throws Exception {
		return mockMvc.perform(put("/api/v1/members/me/profile").header(HttpHeaders.AUTHORIZATION, bearer(memberId))
			.contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private Long saveFile(Long uploaderId, String folder) {
		return fileRepository.save(File.register(uploaderId, "사진.png",
			folder + "/" + uploaderId + "/" + UUID.randomUUID() + ".png", "image/png", 1024)).getFileId();
	}

	private String bearer(long memberId) {
		return "Bearer " + jwtProvider.createAccessToken(memberId, "USER");
	}
}
