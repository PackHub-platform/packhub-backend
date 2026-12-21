package com.example.packhub.domain.admin.service;

import com.example.packhub.domain.admin.dto.AdminMemberFilter;
import com.example.packhub.domain.admin.dto.AdminMemberListItemResponse;
import com.example.packhub.domain.admin.dto.AdminMemberListItemResponse.SubscriptionLabel;
import com.example.packhub.domain.admin.dto.AdminMemberPageResponse;
import com.example.packhub.domain.admin.dto.AdminMemberSearchRequest;
import com.example.packhub.domain.admin.dto.AdminMemberSummaryResponse;
import com.example.packhub.domain.admin.dto.AdminMemberSummaryResponse.PlanCount;
import com.example.packhub.domain.admin.repository.AdminMemberQueryRepository;
import com.example.packhub.domain.admin.repository.AdminMemberRow;
import com.example.packhub.domain.member.entity.MemberStatus;
import com.example.packhub.domain.member.entity.MemberType;
import com.example.packhub.domain.member.entity.Role;
import com.example.packhub.domain.subscription.entity.Plan;
import com.example.packhub.domain.subscription.entity.Subscription;
import com.example.packhub.domain.subscription.entity.SubscriptionStatus;
import com.example.packhub.domain.subscription.repository.PlanRepository;
import com.example.packhub.domain.subscription.repository.SubscriptionRepository;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 회원 관리: 회원 현황·목록 (15-1). 관리자 계정(ADMIN)은 세지도, 목록에 넣지도 않는다 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminMemberService {

	private final AdminMemberQueryRepository adminMemberQueryRepository;
	private final SubscriptionRepository subscriptionRepository;
	private final PlanRepository planRepository;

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
