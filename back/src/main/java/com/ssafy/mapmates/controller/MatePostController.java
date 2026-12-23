package com.ssafy.mapmates.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.dto.post.MatePostCardResponse;
import com.ssafy.mapmates.dto.post.MatePostDetailResponse;
import com.ssafy.mapmates.dto.post.MatePostIdResponse;
import com.ssafy.mapmates.dto.post.MatePostRequest;
import com.ssafy.mapmates.dto.post.MatePostSearch;
import com.ssafy.mapmates.dto.post.RegionCountsResponse;
import com.ssafy.mapmates.service.MatePostService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 동행 모집글. 목록·상세는 누구나, 쓰기는 작성자만. */
@RestController
@RequestMapping("/api/mates")
@RequiredArgsConstructor
public class MatePostController {
    private final MatePostService matePostService;

    /** C1. date 는 startDate = endDate 와 같다. */
    @GetMapping
    public PageResponse<MatePostCardResponse> search(@LoginMember(required = false) LoginUser user,
            @RequestParam(required = false) String countryCode, @RequestParam(required = false) Integer cityId,
            @RequestParam(required = false) Integer areaCode, @RequestParam(required = false) Integer siGunGuCode,
            @RequestParam(required = false) LocalDate startDate, @RequestParam(required = false) LocalDate endDate,
            @RequestParam(required = false) LocalDate date,
            @RequestParam(defaultValue = "false") boolean partialAvailable,
            @RequestParam(required = false) String gender,
            @RequestParam(defaultValue = "false") boolean excludeClosingSoon,
            @RequestParam(required = false) String purpose, @RequestParam(required = false) Integer maxBudgetKrw,
            @RequestParam(required = false) String category, @RequestParam(required = false) String status,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) BigDecimal swLat, @RequestParam(required = false) BigDecimal swLng,
            @RequestParam(required = false) BigDecimal neLat, @RequestParam(required = false) BigDecimal neLng,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        LocalDate from = date != null ? date : startDate;
        LocalDate to = date != null ? date : endDate;
        MatePostSearch q = new MatePostSearch(countryCode, cityId, areaCode, siGunGuCode, from, to, partialAvailable,
                gender, excludeClosingSoon, purpose, maxBudgetKrw, category, status, sort, swLat, swLng, neLat, neLng, keyword, null);
        return matePostService.search(q, user == null ? null : user.id(), page, size);
    }

    /** C13 홈의 지역별 모집 수 */
    @GetMapping("/region-counts")
    public RegionCountsResponse regionCounts(@LoginMember(required = false) LoginUser user,
            @RequestParam(required = false) Integer size) {
        return matePostService.regionCounts(user == null ? null : user.id(), size);
    }

    /** C2 */
    @GetMapping("/{postId:\\d+}")
    public MatePostDetailResponse get(@LoginMember(required = false) LoginUser user, @PathVariable int postId) {
        return matePostService.get(postId, user == null ? null : user.id());
    }

    /** C3 */
    @PostMapping
    public MatePostIdResponse create(@LoginMember LoginUser user, @Valid @RequestBody MatePostRequest req) {
        return matePostService.create(user.id(), req);
    }

    /** C4 */
    @PutMapping("/{postId:\\d+}")
    public MatePostIdResponse update(@LoginMember LoginUser user, @PathVariable int postId,
            @Valid @RequestBody MatePostRequest req) {
        return matePostService.update(user.id(), postId, req);
    }

    /** C5 */
    @PostMapping("/{postId:\\d+}/close")
    public MatePostIdResponse close(@LoginMember LoginUser user, @PathVariable int postId) {
        return matePostService.close(user.id(), postId);
    }

    /** C6 */
    @DeleteMapping("/{postId:\\d+}")
    public Map<String, Boolean> delete(@LoginMember LoginUser user, @PathVariable int postId) {
        matePostService.delete(user.id(), postId);
        return Map.of("deleted", true);
    }
}
