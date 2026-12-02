package com.example.packhub.domain.filter.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 지역 권역 목록 (필터 통합 문서의 필터 4). 업체·의뢰·외주·중고거래·구인구직이 같은 목록을 쓴다.
 * 문서 순서 그대로이고, 화면에서도 이 순서로 보여 준다.
 * DB에는 코드(상수 이름)를 저장하므로, 이미 쓰인 상수 이름은 바꾸지 않는다. 표시명·포함 지역은 자유롭게 고쳐도 된다.
 * NATIONWIDE(전국)는 "지역 제한 없음"이다. 저장하는 값으로도 허용할지는 저장하는 쪽을 만들 때 정한다.
 */
@Getter
@RequiredArgsConstructor
public enum Region {

	NATIONWIDE("전국(전체)", "지역 제한 없음"),
	SEOUL_NORTH("서울 북부", "종로·중·용산·성동·광진·동대문·중랑·성북·강북·도봉·노원·은평·서대문·마포"),
	SEOUL_SOUTH("서울 남부", "양천·강서·구로·금천·영등포·동작·관악·서초·강남·송파·강동"),
	GYEONGGI_NORTH("경기 북부", "고양·파주·의정부·양주·동두천·포천·연천·구리·남양주·가평"),
	GYEONGGI_WEST("경기 서부", "김포·부천·광명·시흥·안산"),
	GYEONGGI_SOUTH("경기 남부", "수원·용인·화성·오산·평택·안성·안양·군포·의왕·과천"),
	GYEONGGI_EAST("경기 동부", "성남·하남·광주·이천·여주·양평"),
	INCHEON_NORTH("인천 북부", "서해구·검단구·부평구·계양구"),
	INCHEON_SOUTH("인천 남부", "제물포구·미추홀구·연수구·남동구"),
	INCHEON_ISLANDS("인천 영종·강화·옹진", "영종구·강화군·옹진군"),
	GANGWON_NORTH("강원 춘천·북부권", "춘천·홍천·철원·화천·양구·인제"),
	GANGWON_SOUTH("강원 원주·남부권", "원주·횡성·영월·평창·정선"),
	GANGWON_EAST("강원 동해안·태백권", "강릉·동해·삼척·속초·고성·양양·태백"),
	DAEJEON("대전", "대전 전역"),
	SEJONG("세종", "세종 전역"),
	CHUNGBUK_CENTRAL("충북 중부", "청주·진천·음성·증평·괴산"),
	CHUNGBUK_NORTH("충북 북부", "충주·제천·단양"),
	CHUNGBUK_SOUTH("충북 남부", "보은·옥천·영동"),
	CHUNGNAM_NORTH("충남 북부", "천안·아산·당진"),
	CHUNGNAM_WEST("충남 서부", "서산·태안·보령·서천·홍성·예산·청양"),
	CHUNGNAM_SOUTH("충남 남부", "공주·논산·계룡·금산·부여"),
	JEONBUK_JEONJU("전북 전주·완주권", "전주·완주"),
	JEONBUK_WEST("전북 서부", "군산·익산·김제·정읍·부안·고창"),
	JEONBUK_EAST("전북 동부", "남원·진안·무주·장수·임실·순창"),
	GWANGJU("광주권", "동구·서구·남구·북구·광산구"),
	JEONNAM_WEST("전남 서부", "목포·무안·신안·함평·영광·영암·해남·완도·진도"),
	JEONNAM_CENTRAL("전남 중부", "나주·담양·장성·화순·강진·장흥"),
	JEONNAM_EAST("전남 동부", "여수·순천·광양·곡성·구례·고흥·보성"),
	DAEGU("대구", "대구 전역·달성군·군위군"),
	GYEONGBUK_WEST("경북 서부", "구미·김천·상주·문경·성주·칠곡·고령"),
	GYEONGBUK_SOUTH("경북 남부", "경산·영천·청도"),
	GYEONGBUK_NORTH("경북 북부", "안동·영주·의성·청송·영양·예천·봉화"),
	GYEONGBUK_EAST("경북 동부", "포항·경주·영덕·울진·울릉"),
	BUSAN_WEST("부산 서부", "강서·사상·사하·북구"),
	BUSAN_CENTRAL("부산 도심권", "중구·서구·동구·영도·부산진·남구"),
	BUSAN_EAST("부산 동부", "해운대·수영·동래·금정·연제·기장"),
	ULSAN("울산", "울산 전역"),
	GYEONGNAM_EAST("경남 동부", "창원·김해·양산·밀양·함안·창녕"),
	GYEONGNAM_WEST("경남 서부", "진주·의령·산청·함양·거창·합천"),
	GYEONGNAM_SOUTH("경남 남해안권", "사천·통영·거제·고성·남해·하동"),
	JEJU_NORTH("제주 북부", "제주시"),
	JEJU_SOUTH("제주 남부", "서귀포시");

	private final String label;
	/** 이 권역에 들어가는 시·군·구 (화면 안내용) */
	private final String areas;
}
