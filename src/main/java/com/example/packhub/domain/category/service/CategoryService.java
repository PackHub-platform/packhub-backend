package com.example.packhub.domain.category.service;

import com.example.packhub.domain.category.dto.CategoryResponse;
import com.example.packhub.domain.category.entity.Category;
import com.example.packhub.domain.category.entity.CategoryDomain;
import com.example.packhub.domain.category.repository.CategoryRepository;
import com.example.packhub.global.error.BusinessException;
import com.example.packhub.global.error.ErrorCode;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryService {

	private final CategoryRepository categoryRepository;

	/** 대분류와 소분류를 각각 sortOrder 순서로 돌려준다 */
	public List<CategoryResponse> getCategories(CategoryDomain domain) {
		List<Category> categories = categoryRepository.findByDomainAndIsActiveTrueOrderBySortOrderAscCategoryIdAsc(domain);
		Map<Long, List<Category>> childrenByParentId = categories.stream()
			.filter(category -> !category.isParent())
			.collect(Collectors.groupingBy(Category::getParentId));

		return categories.stream()
			.filter(Category::isParent)
			.map(parent -> CategoryResponse.of(parent, childrenByParentId.getOrDefault(parent.getCategoryId(), List.of())))
			.toList();
	}

	/**
	 * 목록 필터로 받은 분류를 소분류 ID 목록으로 바꾼다. 대분류면 그 아래 소분류 전체, 소분류면 자기 자신이다.
	 * 없는 분류거나 다른 사용처의 분류면 400 INVALID_CATEGORY
	 */
	public List<Long> findFilterIds(Long categoryId, CategoryDomain domain) {
		Category category = categoryRepository.findById(categoryId)
			.filter(found -> found.getDomain() == domain)
			.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CATEGORY));
		if (!category.isParent()) {
			return List.of(categoryId);
		}
		return categoryRepository.findByParentId(categoryId).stream()
			.map(Category::getCategoryId)
			.toList();
	}

	/** 여러 분류를 받는 목록 필터. 분류마다 findFilterIds로 펼친 소분류를 합친다 (하나라도 맞으면 찾는다) */
	public List<Long> findFilterIds(Collection<Long> categoryIds, CategoryDomain domain) {
		return categoryIds.stream()
			.distinct()
			.flatMap(categoryId -> findFilterIds(categoryId, domain).stream())
			.distinct()
			.toList();
	}

	/** 고를 수 없는 분류(없음, 대분류, 다른 사용처, 사용 중지)면 400 INVALID_CATEGORY */
	public void validateSelectable(Long categoryId, CategoryDomain domain) {
		categoryRepository.findById(categoryId)
			.filter(category -> category.isSelectableIn(domain))
			.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CATEGORY));
	}

	/** 여러 분류를 저장할 때. 하나라도 고를 수 없는 분류면 400 INVALID_CATEGORY */
	public void validateSelectable(Collection<Long> categoryIds, CategoryDomain domain) {
		categoryIds.stream().distinct().forEach(categoryId -> validateSelectable(categoryId, domain));
	}

	/** ID 순서와 상관없이 찾은 분류만 돌려준다 */
	public List<Category> findAll(Collection<Long> categoryIds) {
		return categoryRepository.findAllById(categoryIds);
	}
}
