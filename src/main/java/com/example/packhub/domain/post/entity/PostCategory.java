package com.example.packhub.domain.post.entity;

import com.example.packhub.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 게시글이 고른 카테고리(소분류). 대분류는 Category.parentId로 알 수 있어 저장하지 않는다.
 * 글당 여러 개를 고를 수 있고, 고른 소분류마다 한 행이다. 같은 소분류는 한 번만 저장한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostCategory extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long postCategoryId;

	@Column(nullable = false)
	private Long postId;

	@Column(nullable = false)
	private Long categoryId;

	public static PostCategory of(Long postId, Long categoryId) {
		PostCategory postCategory = new PostCategory();
		postCategory.postId = postId;
		postCategory.categoryId = categoryId;
		return postCategory;
	}
}
