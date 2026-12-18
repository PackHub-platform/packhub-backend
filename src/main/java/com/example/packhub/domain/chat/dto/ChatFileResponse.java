package com.example.packhub.domain.chat.dto;

import com.example.packhub.domain.file.entity.File;

/**
 * 파일 메시지의 파일 ("첨부자료.pdf · 1.2MB"). url은 1시간 동안만 열리는 조회용 주소다.
 */
public record ChatFileResponse(Long fileId, String url, String originalName, String contentType, Long sizeBytes) {

	public static ChatFileResponse of(File file, String url) {
		return new ChatFileResponse(file.getFileId(), url, file.getOriginalName(), file.getContentType(),
			file.getSizeBytes());
	}
}
