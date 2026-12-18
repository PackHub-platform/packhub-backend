package com.example.packhub.global.toss.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 빌링키·결제 응답의 card 필드 중 쓰는 것만.
 *
 * @param issuerCode 카드 발급사 두 자리 코드 (TossCardCompany 참고)
 * @param number     일부가 가려진 카드 번호 (예: 43301234****123*)
 * @param cardType   신용, 체크, 기프트 중 하나
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TossCard(String issuerCode, String number, String cardType) {
}
