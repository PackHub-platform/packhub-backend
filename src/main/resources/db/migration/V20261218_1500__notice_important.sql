-- 중요 공지 표시 (13-2). 사용자 공지 목록에서 중요 공지를 맨 위에 보여 준다
ALTER TABLE `Notice`
	ADD COLUMN `isImportant` BOOLEAN NOT NULL DEFAULT FALSE COMMENT '중요 공지 여부. 목록 맨 위에 보인다' AFTER `status`;
