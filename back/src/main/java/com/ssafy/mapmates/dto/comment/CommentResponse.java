package com.ssafy.mapmates.dto.comment;

import java.util.List;

import com.ssafy.mapmates.dto.member.MemberSummaryResponse;

/**
 * 댓글 하나 (C10). 답글은 댓글 안 replies 에 모두 넣는다 (1단계, 답글의 replies 는 빈 목록).
 * 지운 댓글은 content 가 null, deleted 가 true 다. createdAt 은 UTC(Z)다.
 * isAuthor 는 모집글 작성자가 쓴 댓글인지, isMine 은 내가 쓴 댓글인지다.
 */
public record CommentResponse(
        int commentId,
        String content,
        String createdAt,
        MemberSummaryResponse author,
        boolean isAuthor,
        boolean isMine,
        boolean deleted,
        List<CommentResponse> replies) {
}
