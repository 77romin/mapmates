package com.ssafy.mapmates.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.dto.match.MatchRunRequest;
import com.ssafy.mapmates.dto.match.MatchRunResponse;
import com.ssafy.mapmates.service.MatchService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/match")
@RequiredArgsConstructor
public class MatchController {
    private final MatchService matchService;

    /** E2 */
    @PostMapping("/runs")
    public MatchRunResponse run(@LoginMember LoginUser user, @Valid @RequestBody MatchRunRequest req) {
        return matchService.run(user.id(), req);
    }
}
