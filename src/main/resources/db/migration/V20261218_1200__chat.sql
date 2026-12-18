-- 채팅(12) 폴링 API (2026-12-17 결정). ERD 파일·ERDCloud에는 아직 미반영.

-- 같은 대상(게시글 또는 업체)에 같은 회원이 채팅하기를 다시 누르면 기존 방을 다시 연다.
-- 동시에 두 번 눌러도 DB가 방 하나만 남긴다. 업체 방은 postId가, 게시글 방은 companyId가 NULL이고 NULL끼리는 중복으로 보지 않는다
ALTER TABLE `ChatRoom`
	ADD CONSTRAINT `UK_CHATROOM_POST_INQUIRER` UNIQUE (`postId`, `inquirerId`),
	ADD CONSTRAINT `UK_CHATROOM_COMPANY_INQUIRER` UNIQUE (`companyId`, `inquirerId`);

-- 한 방에 같은 회원은 한 번만 참여한다. 내 채팅방 목록은 memberId로 찾는다
ALTER TABLE `ChatParticipant`
	ADD CONSTRAINT `UK_CHATPARTICIPANT_ROOM_MEMBER` UNIQUE (`chatRoomId`, `memberId`),
	ADD INDEX `IDX_CHATPARTICIPANT_MEMBER` (`memberId`);

-- 방별로 메시지 번호 순서대로 읽는다 (새 메시지 폴링: chatMessageId > after)
ALTER TABLE `ChatMessage`
	ADD INDEX `IDX_CHATMESSAGE_ROOM` (`chatRoomId`, `chatMessageId`);
