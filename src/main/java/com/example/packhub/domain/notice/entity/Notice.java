package com.example.packhub.domain.notice.entity;

import com.example.packhub.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 공지사항 (13-2). 관리자가 작성한다 (15-8) */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notice extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long noticeId;

	/** 작성한 관리자 */
	@Column(nullable = false)
	private Long authorId;

	@Column(nullable = false, length = 200)
	private String title;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String content;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private NoticeStatus status;

	/** 중요 공지. 사용자 목록 맨 위에 보인다 */
	@Column(nullable = false)
	private boolean isImportant;

	private Long attachmentFileId;

	/** 조회수. 쓰는 화면이 없어 기록하지 않는다 */
	@Column(nullable = false)
	private int viewCount;

	private LocalDateTime deletedAt;

	public static Notice write(Long authorId, String title, String content, NoticeStatus status, boolean important,
		Long attachmentFileId) {
		Notice notice = new Notice();
		notice.authorId = authorId;
		notice.update(title, content, status, important, attachmentFileId);
		return notice;
	}

	/** 작성한 관리자(authorId)는 바꾸지 않는다 */
	public void update(String title, String content, NoticeStatus status, boolean important, Long attachmentFileId) {
		this.title = title;
		this.content = content;
		this.status = status;
		this.isImportant = important;
		this.attachmentFileId = attachmentFileId;
	}
}
