package com.example.packhub.domain.admin.repository;

import com.example.packhub.domain.admin.dto.OperationType;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 관리자 운영 관리 목록(15-4) 조회 전용. 신고·문의·공지·게시글 네 테이블을 UNION ALL로 합쳐 최신 순으로 자른다.
 * 읽기만 한다. 게시글(승완 테이블)을 바꾸는 일은 PostModerationService를 부른다.
 * 삭제된 문의·공지·게시글은 빼고, 숨긴 공지·게시글은 다시 노출해야 하므로 넣는다.
 */
@Repository
@RequiredArgsConstructor
public class OperationQueryRepository {

	/** 유형별 조건(:type, :keyword)을 각 SELECT 안에서 걸어, 고르지 않은 유형의 테이블은 읽지 않게 한다 */
	private static final String UNION = """
		SELECT 'REPORT' AS type, reportId AS id, reason AS title, status, NULL AS postType, createdAt
		FROM Report
		WHERE (:type IS NULL OR :type = 'REPORT')
		  AND (:keyword IS NULL OR targetSnapshot LIKE :keyword ESCAPE '!')
		UNION ALL
		SELECT 'INQUIRY', inquiryId, title, status, NULL, createdAt
		FROM Inquiry
		WHERE deletedAt IS NULL
		  AND (:type IS NULL OR :type = 'INQUIRY')
		  AND (:keyword IS NULL OR title LIKE :keyword ESCAPE '!')
		UNION ALL
		SELECT 'NOTICE', noticeId, title, status, NULL, createdAt
		FROM Notice
		WHERE deletedAt IS NULL
		  AND (:type IS NULL OR :type = 'NOTICE')
		  AND (:keyword IS NULL OR title LIKE :keyword ESCAPE '!')
		UNION ALL
		SELECT 'POST', postId, title, visibility, postType, createdAt
		FROM Post
		WHERE deletedAt IS NULL
		  AND (:type IS NULL OR :type = 'POST')
		  AND (:keyword IS NULL OR title LIKE :keyword ESCAPE '!')
		""";

	private final NamedParameterJdbcTemplate jdbcTemplate;

	/**
	 * 최신 순(등록 시각, 같으면 유형·ID 역순) 한 페이지.
	 *
	 * @param keyword LIKE 패턴('!'로 이스케이프). null이면 검색어 조건 없음
	 */
	public List<Row> search(OperationType type, String keyword, int offset, int limit) {
		MapSqlParameterSource params = params(type, keyword).addValue("offset", offset).addValue("limit", limit);
		return jdbcTemplate.query("SELECT * FROM (" + UNION + ") o ORDER BY o.createdAt DESC, o.type DESC, o.id DESC"
				+ " LIMIT :limit OFFSET :offset", params,
			(rs, rowNum) -> new Row(OperationType.valueOf(rs.getString("type")), rs.getLong("id"),
				rs.getString("title"), rs.getString("status"), rs.getString("postType"),
				toLocalDateTime(rs.getTimestamp("createdAt"))));
	}

	public long count(OperationType type, String keyword) {
		Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM (" + UNION + ") o", params(type, keyword),
			Long.class);
		return count == null ? 0 : count;
	}

	private MapSqlParameterSource params(OperationType type, String keyword) {
		return new MapSqlParameterSource()
			.addValue("type", type == null ? null : type.name())
			.addValue("keyword", keyword);
	}

	private LocalDateTime toLocalDateTime(Timestamp timestamp) {
		return timestamp == null ? null : timestamp.toLocalDateTime();
	}

	/** @param title 신고는 사유 코드(ReportReason 이름), 나머지는 제목 */
	public record Row(OperationType type, Long id, String title, String status, String postType,
		LocalDateTime createdAt) {
	}
}
