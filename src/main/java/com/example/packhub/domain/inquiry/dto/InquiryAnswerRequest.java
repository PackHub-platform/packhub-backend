package com.example.packhub.domain.inquiry.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 관리자 문의 답변 (15-6) */
public record InquiryAnswerRequest(@NotBlank @Size(max = 20_000) String answerContent) {
}
