package com.example.packhub.domain.post.dto;

import com.example.packhub.domain.file.entity.File;
import com.example.packhub.domain.post.entity.AttachType;

/** 첨부 하나. url은 유효 시간이 있는 조회용 주소라 저장해 두고 다시 쓰지 않는다 */
public record PostAttachmentResponse(Long fileId, AttachType attachType, String originalName, Long sizeBytes,
	String url) {

	public static PostAttachmentResponse of(File file, AttachType attachType, String url) {
		return new PostAttachmentResponse(file.getFileId(), attachType, file.getOriginalName(), file.getSizeBytes(),
			url);
	}
}
