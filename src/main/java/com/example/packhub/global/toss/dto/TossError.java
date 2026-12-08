package com.example.packhub.global.toss.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** 토스 API v1 에러 객체 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TossError(String code, String message) {
}
