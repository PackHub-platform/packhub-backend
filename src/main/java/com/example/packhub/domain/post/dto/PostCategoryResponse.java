package com.example.packhub.domain.post.dto;

/** 글이 고른 소분류와 그 대분류 (업체 상세의 categories와 같은 모양) */
public record PostCategoryResponse(Long categoryId, String name, Long parentId, String parentName) {
}
