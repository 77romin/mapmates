package com.ssafy.mapmates.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.dto.attraction.AttractionResponse;
import com.ssafy.mapmates.dto.attraction.AttractionSearch;
import com.ssafy.mapmates.service.AttractionService;

import lombok.RequiredArgsConstructor;

/** 장소 검색. 로그인 없이 쓸 수 있다. */
@RestController
@RequestMapping("/api/attractions")
@RequiredArgsConstructor
public class AttractionController {
    private final AttractionService attractionService;

    /** B7. keyword·cityId·areaCode 중 하나는 필수. countryCode·contentTypeId 는 함께 거르는 조건, siGunGuCode 는 areaCode 와 함께. */
    @GetMapping
    public PageResponse<AttractionResponse> search(@RequestParam(required = false) String keyword,
            @RequestParam(required = false) String countryCode, @RequestParam(required = false) Integer cityId,
            @RequestParam(required = false) Integer areaCode, @RequestParam(required = false) Integer siGunGuCode,
            @RequestParam(required = false) Integer contentTypeId, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return attractionService.search(
                new AttractionSearch(keyword, countryCode, cityId, areaCode, siGunGuCode, contentTypeId), page, size);
    }
}
