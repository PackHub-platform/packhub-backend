package com.example.packhub.domain.admin.service;

import com.example.packhub.domain.admin.dto.AdminAutoRenewRequest;
import com.example.packhub.domain.admin.dto.AdminMemberAccountRequest;
import com.example.packhub.domain.admin.dto.AdminMemberDetailResponse;
import com.example.packhub.domain.admin.dto.AdminMemberFilter;
import com.example.packhub.domain.admin.dto.AdminMemberListItemResponse;
import com.example.packhub.domain.admin.dto.AdminMemberListItemResponse.SubscriptionLabel;
import com.example.packhub.domain.admin.dto.AdminMemberPageResponse;
import com.example.packhub.domain.admin.dto.AdminMemberSearchRequest;
import com.example.packhub.domain.admin.dto.AdminMemberSummaryResponse;
import com.example.packhub.domain.admin.dto.AdminMemberSummaryResponse.PlanCount;
import com.example.packhub.domain.admin.entity.MemberAdminMemo;
import com.example.packhub.domain.admin.repository.AdminMemberQueryRepository;
import com.example.packhub.domain.admin.repository.AdminMemberRow;
import com.example.packhub.domain.admin.repository.MemberAdminMemoRepository;
import com.example.packhub.domain.company.entity.Company;
import com.example.packhub.domain.company.repository.CompanyRepository;
import com.example.packhub.domain.member.entity.Member;
import com.example.packhub.domain.member.entity.MemberStatus;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.entity.Role;
import com.example.packhub.domain.member.repository.MemberRepository;
import com.example.packhub.domain.member.service.MemberModerationService;
import com.example.packhub.domain.member.service.WithdrawalService;
import com.example.packhub.domain.subscription.entity.PaymentStatus;
import com.example.packhub.domain.subscription.entity.Plan;
import com.example.packhub.domain.subscription.entity.Subscription;
import com.example.packhub.domain.subscription.entity.SubscriptionStatus;
import com.example.packhub.domain.subscription.repository.PaymentRepository;
import com.example.packhub.domain.subscription.repository.PlanRepository;
import com.example.packhub.domain.subscription.service.SubscriptionService;
import com.example.packhub.domain.subscription.repository.SubscriptionRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 회원 관리: 회원 현황·목록 (15-1), 회원 통합 관리 팝업 (15-2 일반회원, 15-3 기업회원).
 * 관리자 계정(ADMIN)은 세지도, 목록·팝업에 넣지도 않는다. 회원 상태는 MemberModerationService(승완)로만 바꾼다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminMemberService {

	private final AdminMemberQueryRepository adminMemberQueryRepository;
	private final SubscriptionRepository subscriptionRepository;
	private final PlanRepository planRepository;
	private final MemberRepository memberRepository;
	private final CompanyRepository companyRepository;
	private final MemberAdminMemoRepository memberAdminMemoRepository;
	private final MemberModerationService memberModerationService;
	private final WithdrawalService withdrawalService;
	private final SubscriptionService subscriptionService;
	private final PaymentRepository paymentRepository;

	/** 상단 현황: 탈퇴 제외(정지 포함) 일반·기업회원 수와 기업회원의 이용 중 이용권 플랜별 인원 */
	public AdminMemberSummaryResponse getSummary() {
		Map<MemberType, Long> memberCounts = new HashMap<>();
		for (Object[] row : adminMemberQueryRepository.countByMemberType(Role.USER, MemberStatus.WITHDRAWN)) {
			memberCounts.put((MemberType) row[0], (Long) row[1]);
		}
		Map<Long, Long> planCounts = new HashMap<>();
		for (Object[] row : adminMemberQueryRepository.countInUseByPlan(Role.USER, MemberType.COMPANY,
			MemberStatus.WITHDRAWN, SubscriptionRepository.RENEWING, SubscriptionStatus.CANCEL_SCHEDULED,
			LocalDate.now())) {
			planCounts.put((Long) row[0], (Long) row[1]);
		}

		List<PlanCount> companyPlans = planRepository.findAll(Sort.by("planId")).stream()
			.map(plan -> new PlanCount(plan.getPlanId(), plan.getCode(), plan.getName(), plan.getMonthlyPrice(),
				planCounts.getOrDefault(plan.getPlanId(), 0L)))
			.toList();
		long companyCount = memberCounts.getOrDefault(MemberType.COMPANY, 0L);
		long subscribed = companyPlans.stream().mapToLong(PlanCount::memberCount).sum();
		return new AdminMemberSummaryResponse(memberCounts.getOrDefault(MemberType.GENERAL, 0L), companyCount,
			companyPlans, companyCount - subscribed);
	}

	/** 회원 목록: 필터·검색어(이름·업체명)로 거르고 가입 최신 순 */
	public AdminMemberPageResponse getMembers(AdminMemberSearchRequest request) {
		AdminMemberFilter filter = request.filter();
		MemberType memberType = filter == AdminMemberFilter.GENERAL ? MemberType.GENERAL
			: filter == AdminMemberFilter.COMPANY ? MemberType.COMPANY : null;
		MemberStatus status = filter == null ? null : switch (filter) {
			case SUSPENDED -> MemberStatus.SUSPENDED;
			case ACTIVE -> MemberStatus.ACTIVE;
			case WITHDRAWN -> MemberStatus.WITHDRAWN;
			case GENERAL, COMPANY -> null;
		};
		// 상태를 고르지 않았으면(기본·일반·기업) 탈퇴한 회원을 뺀다
		boolean excludeWithdrawn = status == null;

		Page<AdminMemberRow> rows = adminMemberQueryRepository.search(Role.USER, memberType, status,
			excludeWithdrawn, MemberStatus.WITHDRAWN, likePattern(request.keyword()),
			PageRequest.of(request.page() - 1, request.size()));

		Map<Long, Subscription> subscriptions = subscriptionsInUse(rows.getContent());
		Map<Long, Plan> plans = subscriptions.isEmpty() ? Map.of()
			: planRepository.findAll().stream().collect(Collectors.toMap(Plan::getPlanId, Function.identity()));
		return AdminMemberPageResponse.of(rows.map(row -> new AdminMemberListItemResponse(row.memberId(),
			row.memberType(), row.name(), row.companyName(), row.status(),
			label(subscriptions.get(row.memberId()), plans))));
	}

	/** 회원 통합 관리 팝업. 없는 회원·관리자 계정이면 404 MEMBER_NOT_FOUND */
	public AdminMemberDetailResponse getMember(Long memberId) {
		Member member = memberRepository.findById(memberId)
			.filter(found -> found.getRole() == Role.USER)
			.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
		return detail(member);
	}

	/**
	 * 기업회원의 자동결제 변경 (15-3). 갱신 중단은 해지 예약, 정상은 해지 예약 취소와 같다 (SubscriptionService).
	 * 이미 그 상태면 바꾸지 않는다.
	 *
	 * @throws BusinessException MEMBER_NOT_FOUND(없는 회원·관리자 계정), SUBSCRIPTION_NOT_FOUND(이용 중 이용권 없음, 일반회원),
	 *                           PAYMENT_RESULT_PENDING(결과 확인 중인 결제)
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public AdminMemberDetailResponse changeAutoRenew(Long memberId, AdminAutoRenewRequest request) {
		Member member = memberRepository.findForUpdateByMemberId(memberId)
			.filter(found -> found.getRole() == Role.USER)
			.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
		subscriptionService.changeAutoRenewByAdmin(memberId, request.autoRenew());
		return detail(member);
	}

	/**
	 * 계정 관리 저장. 상태가 바뀌면 정지·해제(사유 필수, 상태 변경 이력에도 남음)하고, 사유는 상태와 관계없이 회원 메모에 덮어쓴다.
	 * 상태가 그대로인데 사유가 비었으면 메모를 지운다.
	 *
	 * <p>회원 행을 먼저 잠가 같은 회원을 두 관리자가 동시에 저장해도 차례대로 처리한다 (메모 첫 저장이 겹쳐 UNIQUE에 걸리지 않게).
	 * READ_COMMITTED: 잠금을 기다린 뒤 앞의 저장이 남긴 메모를 보기 위해서다.
	 *
	 * <p>삭제(WITHDRAWN)는 회원 탈퇴(10-6)와 같은 처리를 하고 되돌릴 수 없다. 사유는 상태 변경 이력에 남기고, 메모는 탈퇴 처리에서 지운다.
	 *
	 * @throws BusinessException MEMBER_NOT_FOUND(없는 회원·관리자 계정), INVALID_MEMBER_STATUS_TRANSITION(탈퇴한 회원),
	 *                           INVALID_INPUT(상태를 바꾸는데 사유가 없음), PAYMENT_RESULT_PENDING(삭제할 때 결과 확인 중인 결제)
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public AdminMemberDetailResponse updateAccount(Long adminId, Long memberId, AdminMemberAccountRequest request) {
		Member member = memberRepository.findForUpdateByMemberId(memberId)
			.filter(found -> found.getRole() == Role.USER)
			.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
		// 탈퇴한 회원은 여기서 먼저 막는다. MemberModerationService는 사유를 상태보다 먼저 검사해서, 사유가 비면 400이 된다
		if (member.getStatus() == MemberStatus.WITHDRAWN) {
			throw new BusinessException(ErrorCode.INVALID_MEMBER_STATUS_TRANSITION);
		}
		if (request.status() == MemberStatus.WITHDRAWN) {
			if (request.reason() == null) {
				throw new BusinessException(ErrorCode.INVALID_INPUT);
			}
			withdrawalService.withdrawByAdmin(memberId, adminId, request.reason());
			return detail(member);
		}

		if (request.status() != member.getStatus()) {
			if (request.status() == MemberStatus.SUSPENDED) {
				memberModerationService.suspend(memberId, adminId, request.reason());
			} else {
				memberModerationService.activate(memberId, adminId, request.reason());
			}
		}
		saveMemo(memberId, adminId, request.reason());
		return detail(member);
	}

	private void saveMemo(Long memberId, Long adminId, String reason) {
		Optional<MemberAdminMemo> memo = memberAdminMemoRepository.findByMemberId(memberId);
		if (reason == null) {
			memo.ifPresent(memberAdminMemoRepository::delete);
		} else if (memo.isPresent()) {
			memo.get().overwrite(reason, adminId);
		} else {
			memberAdminMemoRepository.save(MemberAdminMemo.write(memberId, reason, adminId));
		}
	}

	private AdminMemberDetailResponse detail(Member member) {
		String companyName = member.getMemberType() == MemberType.COMPANY
			? companyRepository.findByMemberIdAndDeletedAtIsNull(member.getMemberId()).map(Company::getName).orElse(null)
			: null;
		AdminMemberDetailResponse.Memo memo = memberAdminMemoRepository.findByMemberId(member.getMemberId())
			.map(found -> new AdminMemberDetailResponse.Memo(found.getMemo(), found.getUpdatedAt(),
				memberRepository.findById(found.getUpdatedBy()).map(Member::getName).orElse(null)))
			.orElse(null);
		if (member.getMemberType() != MemberType.COMPANY) {
			return new AdminMemberDetailResponse(member.getMemberId(), member.getMemberType(), member.getName(),
				null, member.getStatus(), memo, null, List.of());
		}
		AdminMemberDetailResponse.SubscriptionDetail subscription = subscriptionRepository
			.findInUse(member.getMemberId(), LocalDate.now())
			.map(found -> AdminMemberDetailResponse.SubscriptionDetail.of(found,
				planRepository.findById(found.getPlanId()).orElseThrow()))
			.orElse(null);
		List<AdminMemberDetailResponse.PaymentRow> payments = paymentRepository
			.findTop5ByMemberIdAndStatusNotOrderByPaymentIdDesc(member.getMemberId(), PaymentStatus.PENDING).stream()
			.map(AdminMemberDetailResponse.PaymentRow::from)
			.toList();
		return new AdminMemberDetailResponse(member.getMemberId(), member.getMemberType(), member.getName(),
			companyName, member.getStatus(), memo, subscription, payments);
	}

	/** 회원마다 이용 중 이용권 하나 (여러 개면 가장 최근 것, findInUse와 같음) */
	private Map<Long, Subscription> subscriptionsInUse(List<AdminMemberRow> rows) {
		List<Long> companyMemberIds = rows.stream()
			.filter(row -> row.memberType() == MemberType.COMPANY)
			.map(AdminMemberRow::memberId)
			.toList();
		if (companyMemberIds.isEmpty()) {
			return Map.of();
		}
		Map<Long, Subscription> result = new HashMap<>();
		for (Subscription subscription : subscriptionRepository.findInUseByMemberIds(companyMemberIds,
			LocalDate.now())) {
			result.putIfAbsent(subscription.getMemberId(), subscription);
		}
		return result;
	}

	private SubscriptionLabel label(Subscription subscription, Map<Long, Plan> plans) {
		if (subscription == null) {
			return null;
		}
		Plan plan = plans.get(subscription.getPlanId());
		return new SubscriptionLabel(plan.getName(), plan.getMonthlyPrice(), subscription.getBillingCycle(),
			subscription.getGrantType());
	}

	private String likePattern(String keyword) {
		if (keyword == null) {
			return null;
		}
		return "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
	}
}
