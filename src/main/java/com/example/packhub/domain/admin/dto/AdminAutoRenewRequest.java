package com.example.packhub.domain.admin.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 관리자 기업회원 팝업의 자동결제 변경 (15-3).
 *
 * @param autoRenew false면 갱신 중단(해지 예약: 종료일까지 이용, 다음 결제 안 함, 환불 없음), true면 정상(해지 예약 취소)
 */
public record AdminAutoRenewRequest(@NotNull Boolean autoRenew) {
}
