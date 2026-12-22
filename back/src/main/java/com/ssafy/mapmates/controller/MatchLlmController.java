package com.ssafy.mapmates.controller;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.dto.match.CriteriaExtractRequest;
import com.ssafy.mapmates.dto.match.CriteriaExtractResponse;
import com.ssafy.mapmates.dto.match.ExplanationRequest;
import com.ssafy.mapmates.dto.match.ExplanationResponse;
import com.ssafy.mapmates.service.MatchCriteriaService;
import com.ssafy.mapmates.service.MatchExplanationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** LLM 을 쓰는 매칭 API. 문장에서 조건 뽑기(E1)와 추천 이유 설명(E3). 검색(E2)은 MatchController 에 있다. */
@RestController
@RequestMapping("/api/match")
@RequiredArgsConstructor
public class MatchLlmController {
    private final MatchCriteriaService criteriaService;
    private final MatchExplanationService explanationService;

    /** E1 */
    @PostMapping("/criteria")
    public CriteriaExtractResponse criteria(@LoginMember LoginUser user, @Valid @RequestBody CriteriaExtractRequest req) {
        return criteriaService.extract(user.id(), req);
    }

    /** E3. 본문을 비우면 상위 3개를 설명한다. */
    @PostMapping("/runs/{runId}/explanations")
    public ExplanationResponse explanations(@LoginMember LoginUser user, @PathVariable int runId,
            @Valid @RequestBody(required = false) ExplanationRequest req) {
        return explanationService.explain(user.id(), runId, req == null ? null : req.resultIds());
    }
}
