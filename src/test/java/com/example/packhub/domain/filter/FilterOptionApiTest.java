package com.example.packhub.domain.filter;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.packhub.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/** 필터 통합 문서의 필터 3·4 선택지 목록 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class FilterOptionApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void 지역_목록은_로그인_없이_문서_순서대로_42개를_코드_표시명_포함지역으로_반환한다() throws Exception {
		mockMvc.perform(get("/api/v1/regions"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(42))
			.andExpect(jsonPath("$.data[0].code").value("NATIONWIDE"))
			.andExpect(jsonPath("$.data[0].label").value("전국(전체)"))
			.andExpect(jsonPath("$.data[0].areas").value("지역 제한 없음"))
			.andExpect(jsonPath("$.data[3].code").value("GYEONGGI_NORTH"))
			.andExpect(jsonPath("$.data[3].label").value("경기 북부"))
			.andExpect(jsonPath("$.data[3].areas").value("고양·파주·의정부·양주·동두천·포천·연천·구리·남양주·가평"))
			.andExpect(jsonPath("$.data[41].code").value("JEJU_SOUTH"))
			.andExpect(jsonPath("$.data[41].label").value("제주 남부"));
	}

	@Test
	void 제작_거래_조건_목록은_로그인_없이_문서_순서대로_16개를_코드와_표시명으로_반환한다() throws Exception {
		mockMvc.perform(get("/api/v1/production-conditions"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(16))
			.andExpect(jsonPath("$.data[0].code").value("SMALL_BATCH"))
			.andExpect(jsonPath("$.data[0].label").value("소량제작 가능"))
			.andExpect(jsonPath("$.data[15].code").value("EQUIPMENT_INSTALLATION"))
			.andExpect(jsonPath("$.data[15].label").value("설비 설치·시운전·A/S 지원"));
	}
}
