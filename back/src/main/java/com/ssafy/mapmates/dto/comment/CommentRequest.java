package com.ssafy.mapmates.dto.comment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 댓글·답글 쓰기 (C11). 답글이면 parentId 에 댓글 ID 를 넣는다. */
public record CommentRequest(
        @NotBlank @Size(max = 500) String content,
        Integer parentId) {
}
