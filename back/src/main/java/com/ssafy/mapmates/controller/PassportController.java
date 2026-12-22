package com.ssafy.mapmates.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.dto.mileage.MileageItemResponse;
import com.ssafy.mapmates.dto.passport.AtlasResponse;
import com.ssafy.mapmates.dto.passport.PassportResponse;
import com.ssafy.mapmates.dto.review.ReviewRequest;
import com.ssafy.mapmates.dto.review.ReviewResponse;
import com.ssafy.mapmates.service.MileageService;
import com.ssafy.mapmates.service.PassportService;
import com.ssafy.mapmates.service.ReviewService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 평가와 여행 여권 (F1~F4). */
@RestController
@RequiredArgsConstructor
public class PassportController {
    private final ReviewService reviewService;
    private final PassportService passportService;
    private final MileageService mileageService;

    /** F1 */
    @PostMapping("/api/mates/companions/{applicationId}/reviews")
    public ReviewResponse review(@LoginMember LoginUser user, @PathVariable int applicationId, @Valid @RequestBody ReviewRequest req) {
        return reviewService.create(user.id(), applicationId, req);
    }

    /** F2 */
    @GetMapping("/api/members/me/passport")
    public PassportResponse passport(@LoginMember LoginUser user) {
        return passportService.getPassport(user.id());
    }

    /** F3 */
    @GetMapping("/api/members/me/mileage")
    public PageResponse<MileageItemResponse> mileage(@LoginMember LoginUser user,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return mileageService.getMine(user.id(), page, size);
    }

    /** F4 */
    @GetMapping("/api/members/me/atlas")
    public AtlasResponse atlas(@LoginMember LoginUser user) {
        return passportService.getAtlas(user.id());
    }
}
