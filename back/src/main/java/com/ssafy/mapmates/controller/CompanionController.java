package com.ssafy.mapmates.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.dto.mate.ApplicationStatusResponse;
import com.ssafy.mapmates.dto.mate.CompanionResponse;
import com.ssafy.mapmates.dto.mate.CompleteResponse;
import com.ssafy.mapmates.dto.mate.ReceivedApplicationResponse;
import com.ssafy.mapmates.service.CompanionService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/mates")
@RequiredArgsConstructor
public class CompanionController {
    private final CompanionService companionService;

    /** D4 */
    @GetMapping("/applications/received")
    public PageResponse<ReceivedApplicationResponse> received(@LoginMember LoginUser user,
            @RequestParam(required = false) String status, @RequestParam(required = false) Integer postId,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return companionService.getReceived(user.id(), status, postId, page, size);
    }

    /** D5 */
    @PostMapping("/applications/{applicationId}/accept")
    public ApplicationStatusResponse accept(@LoginMember LoginUser user, @PathVariable int applicationId) {
        return companionService.accept(user.id(), applicationId);
    }

    /** D5 */
    @PostMapping("/applications/{applicationId}/reject")
    public ApplicationStatusResponse reject(@LoginMember LoginUser user, @PathVariable int applicationId) {
        return companionService.reject(user.id(), applicationId);
    }

    /** D6 */
    @GetMapping("/companions")
    public PageResponse<CompanionResponse> companions(@LoginMember LoginUser user,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return companionService.getCompanions(user.id(), status, page, size);
    }

    /** D7 */
    @PostMapping("/companions/{applicationId}/cancel")
    public ApplicationStatusResponse cancel(@LoginMember LoginUser user, @PathVariable int applicationId) {
        return companionService.cancel(user.id(), applicationId);
    }

    /** D8 */
    @PostMapping("/companions/{applicationId}/complete")
    public CompleteResponse complete(@LoginMember LoginUser user, @PathVariable int applicationId) {
        return companionService.complete(user.id(), applicationId);
    }
}
