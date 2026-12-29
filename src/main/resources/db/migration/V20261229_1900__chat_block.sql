-- 채팅방 차단 (12-2, 2026-12-29 결정). ERD 파일·ERDCloud에는 아직 미반영.
-- 이 회원이 이 방에서 상대를 차단한 시각. 차단하지 않았으면 NULL이고, 해제하면 다시 NULL이 된다
ALTER TABLE `ChatParticipant`
	ADD COLUMN `blockedAt` DATETIME NULL COMMENT '이 방에서 상대를 차단한 시각(차단 안 함이면 NULL)' AFTER `leftAt`;
