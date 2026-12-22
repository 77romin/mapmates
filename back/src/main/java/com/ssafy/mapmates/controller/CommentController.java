package com.ssafy.mapmates.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.dto.comment.CommentIdResponse;
import com.ssafy.mapmates.dto.comment.CommentRequest;
import com.ssafy.mapmates.dto.comment.CommentResponse;
import com.ssafy.mapmates.service.CommentService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 모집글 댓글. 목록은 누구나, 쓰기는 회원, 지우기는 쓴 사람만. */
@RestController
@RequestMapping("/api/mates/{postId:\\d+}/comments")
@RequiredArgsConstructor
public class CommentController {
    private final CommentService commentService;

    /** C10 */
    @GetMapping
    public PageResponse<CommentResponse> list(@LoginMember(required = false) LoginUser user, @PathVariable int postId,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return commentService.list(postId, user == null ? null : user.id(), page, size);
    }

    /** C11 */
    @PostMapping
    public CommentIdResponse create(@LoginMember LoginUser user, @PathVariable int postId,
            @Valid @RequestBody CommentRequest req) {
        return commentService.create(user.id(), postId, req);
    }

    /** C12 */
    @DeleteMapping("/{commentId:\\d+}")
    public Map<String, Boolean> delete(@LoginMember LoginUser user, @PathVariable int postId, @PathVariable int commentId) {
        commentService.delete(user.id(), postId, commentId);
        return Map.of("deleted", true);
    }
}
