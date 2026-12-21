package com.ssafy.mapmates.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.dto.admin.MemberStatusRequest;
import com.ssafy.mapmates.dto.admin.MemberStatusResponse;
import com.ssafy.mapmates.dto.mileage.AdminMileageItemResponse;
import com.ssafy.mapmates.dto.mileage.MileageCorrectionRequest;
import com.ssafy.mapmates.dto.mileage.MileageCorrectionResponse;
import com.ssafy.mapmates.dto.review.AdminReviewResponse;
import com.ssafy.mapmates.dto.review.ReviewStatusRequest;
import com.ssafy.mapmates.dto.review.ReviewStatusResponse;
import com.ssafy.mapmates.service.AdminMemberService;
import com.ssafy.mapmates.service.MileageService;
import com.ssafy.mapmates.service.ReviewService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 관리자의 평가·마일리지·계정 관리 (H6~H10). */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminOpsController {
    private final ReviewService reviewService;
    private final MileageService mileageService;
    private final AdminMemberService adminMemberService;

    /** H6. flagged=true 면 신고된 평가만 준다. */
    @GetMapping("/reviews")
    public PageResponse<AdminReviewResponse> reviews(@LoginMember(admin = true) LoginUser admin,
            @RequestParam(defaultValue = "false") boolean flagged,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return reviewService.getForAdmin(flagged, page, size);
    }

    /** H7 */
    @PatchMapping("/reviews/{reviewId}")
    public ReviewStatusResponse reviewStatus(@LoginMember(admin = true) LoginUser admin, @PathVariable int reviewId,
            @Valid @RequestBody ReviewStatusRequest req) {
        return reviewService.changeStatus(reviewId, req.status());
    }

    /** H8 */
    @PostMapping("/mileage/corrections")
    public MileageCorrectionResponse correctMileage(@LoginMember(admin = true) LoginUser admin,
            @Valid @RequestBody MileageCorrectionRequest req) {
        return mileageService.correct(req);
    }

    /** H9 */
    @GetMapping("/mileage")
    public PageResponse<AdminMileageItemResponse> mileage(@LoginMember(admin = true) LoginUser admin,
            @RequestParam(required = false) Integer memberId,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return mileageService.getForAdmin(memberId, page, size);
    }

    /** H10 */
    @PatchMapping("/members/{memberId}/status")
    public MemberStatusResponse memberStatus(@LoginMember(admin = true) LoginUser admin, @PathVariable int memberId,
            @Valid @RequestBody MemberStatusRequest req) {
        return adminMemberService.changeStatus(admin.id(), memberId, req);
    }
}
