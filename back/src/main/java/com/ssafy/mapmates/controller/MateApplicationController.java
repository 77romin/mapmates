package com.ssafy.mapmates.controller;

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
import com.ssafy.mapmates.dto.application.ApplyRequest;
import com.ssafy.mapmates.dto.application.ApplyResponse;
import com.ssafy.mapmates.dto.application.SentApplicationResponse;
import com.ssafy.mapmates.service.MateApplicationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 동행 요청 보내기·보낸 요청·취소. 받은 요청과 수락·거절은 CompanionController 에 있다. */
@RestController
@RequestMapping("/api/mates")
@RequiredArgsConstructor
public class MateApplicationController {
    private final MateApplicationService applicationService;

    /** D1 */
    @PostMapping("/{postId:\\d+}/apply")
    public ApplyResponse apply(@LoginMember LoginUser user, @PathVariable int postId, @Valid @RequestBody ApplyRequest req) {
        return applicationService.apply(user.id(), postId, req);
    }

    /** D2 */
    @GetMapping("/applications/sent")
    public PageResponse<SentApplicationResponse> sent(@LoginMember LoginUser user,
            @RequestParam(required = false) String status, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return applicationService.sent(user.id(), status, page, size);
    }

    /** D3 */
    @PostMapping("/applications/{applicationId}/cancel")
    public ApplyResponse cancel(@LoginMember LoginUser user, @PathVariable int applicationId) {
        return applicationService.cancel(user.id(), applicationId);
    }
}
