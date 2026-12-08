package com.example.packhub.global.toss.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** 빌링키 발급 응답(Billing 객체) 중 쓰는 것만. billingKey는 최대 200자의 불투명한 값이라 형식을 검사하지 않는다 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TossBilling(String customerKey, String billingKey, TossCard card) {
}
