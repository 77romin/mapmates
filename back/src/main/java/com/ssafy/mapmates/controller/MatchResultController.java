package com.ssafy.mapmates.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.service.MatchClickService;

import lombok.RequiredArgsConstructor;

/** 추천 결과에 대한 사용자 행동 기록. 검색(E2)은 MatchController 에 있다. */
@RestController
@RequestMapping("/api/match/results")
@RequiredArgsConstructor
public class MatchResultController {
    private final MatchClickService matchClickService;

    /** E4 후보 클릭 기록 */
    @PostMapping("/{resultId}/click")
    public Map<String, Boolean> click(@LoginMember LoginUser user, @PathVariable int resultId) {
        matchClickService.click(user.id(), resultId);
        return Map.of("clicked", true);
    }
}
