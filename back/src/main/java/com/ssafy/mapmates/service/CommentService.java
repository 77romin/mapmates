package com.ssafy.mapmates.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.common.PageResponse.Paging;
import com.ssafy.mapmates.dao.CommentDao;
import com.ssafy.mapmates.dao.MatePostDao;
import com.ssafy.mapmates.dto.comment.CommentIdResponse;
import com.ssafy.mapmates.dto.comment.CommentRequest;
import com.ssafy.mapmates.dto.comment.CommentResponse;
import com.ssafy.mapmates.dto.comment.CommentRow;
import com.ssafy.mapmates.dto.member.Member;
import com.ssafy.mapmates.dto.member.MemberSummaryResponse;
import com.ssafy.mapmates.dto.post.MatePost;

import lombok.RequiredArgsConstructor;

/**
 * 모집글 댓글 C10~C12. 댓글과 답글 1단계만 있다.
 * 지우면 내용만 숨기고 답글은 남긴다 (D36). 차단 관계인 회원과는 서로의 댓글이 안 보이고 답글도 못 단다.
 */
@Service
@RequiredArgsConstructor
public class CommentService {
    private final CommentDao commentDao;
    private final MatePostDao matePostDao;
    private final MatePostService matePostService;

    /** C10 댓글·답글 목록. page 는 댓글 기준이고, 답글은 댓글 안에 모두 넣는다. */
    @Transactional(readOnly = true)
    public PageResponse<CommentResponse> list(int postId, Integer viewerId, Integer page, Integer size) {
        MatePost post = matePostService.requireVisiblePost(postId, viewerId);
        Paging paging = Paging.of(page, size);
        List<CommentRow> top = commentDao.findTopLevel(postId, viewerId, paging.size(), paging.offset());

        Map<Integer, List<CommentResponse>> replies = new LinkedHashMap<>();
        if (!top.isEmpty()) {
            for (CommentRow r : commentDao.findReplies(top.stream().map(CommentRow::getId).toList(), viewerId)) {
                replies.computeIfAbsent(r.getParentId(), k -> new ArrayList<>()).add(toResponse(r, post, viewerId, List.of()));
            }
        }
        List<CommentResponse> items = top.stream()
                .map(c -> toResponse(c, post, viewerId, replies.getOrDefault(c.getId(), List.of())))
                .toList();
        return PageResponse.of(items, paging, commentDao.countTopLevel(postId, viewerId));
    }

    /** C11 댓글·답글 쓰기 */
    @Transactional
    public CommentIdResponse create(int memberId, int postId, CommentRequest req) {
        matePostService.requireVisiblePost(postId, memberId);
        String content = req.content().trim();
        if (content.isEmpty()) throw new ApiException(ErrorCode.INVALID_REQUEST, "댓글 내용을 적어 주세요");

        if (req.parentId() != null) {
            CommentRow parent = commentDao.findById(req.parentId());
            if (parent == null || parent.getPostId() != postId) throw new ApiException(ErrorCode.COMMENT_NOT_FOUND);
            if (parent.getParentId() != null) throw new ApiException(ErrorCode.REPLY_DEPTH_EXCEEDED);
            if (parent.isDeleted()) throw new ApiException(ErrorCode.COMMENT_DELETED);
            if (parent.getMemberId() != memberId && matePostDao.existsBlockBetween(memberId, parent.getMemberId())) {
                throw new ApiException(ErrorCode.BLOCKED_RELATION);
            }
        }

        CommentRow row = new CommentRow();
        row.setPostId(postId);
        row.setMemberId(memberId);
        row.setParentId(req.parentId());
        row.setContent(content);
        commentDao.insert(row);
        return new CommentIdResponse(row.getId());
    }

    /** C12 내 댓글 지우기. 이미 지운 댓글이면 그대로 성공으로 본다. */
    @Transactional
    public void delete(int memberId, int postId, int commentId) {
        CommentRow c = commentDao.findById(commentId);
        if (c == null || c.getPostId() != postId) throw new ApiException(ErrorCode.COMMENT_NOT_FOUND);
        if (c.getMemberId() != memberId) throw new ApiException(ErrorCode.FORBIDDEN, "내 댓글만 지울 수 있어요");
        commentDao.softDelete(commentId);
    }

    private static CommentResponse toResponse(CommentRow c, MatePost post, Integer viewerId, List<CommentResponse> replies) {
        return new CommentResponse(c.getId(), c.isDeleted() ? null : c.getContent(), PlanService.utcText(c.getCreatedAtUtc()),
                author(c), c.getMemberId() == post.getMemberId(), viewerId != null && viewerId == c.getMemberId(),
                c.isDeleted(), replies);
    }

    private static MemberSummaryResponse author(CommentRow c) {
        if (Member.WITHDRAWN.equals(c.getAccountStatus())) return MemberSummaryResponse.withdrawnMember();
        return new MemberSummaryResponse(c.getMemberId(), c.getNickname(), MemberMapping.profileImageUrl(c.getProfileImageKey()),
                c.getGrade(), false);
    }
}
