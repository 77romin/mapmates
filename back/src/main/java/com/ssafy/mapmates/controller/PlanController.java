package com.ssafy.mapmates.controller;

import java.util.Map;
import java.util.List;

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
import com.ssafy.mapmates.dto.plan.PlanRequest;
import com.ssafy.mapmates.dto.plan.PlanResponse;
import com.ssafy.mapmates.dto.plan.PlanSummaryResponse;
import com.ssafy.mapmates.dto.route.RouteRequest;
import com.ssafy.mapmates.dto.route.RouteResponse;
import com.ssafy.mapmates.service.PlanService;
import com.ssafy.mapmates.service.PlanCountries;
import com.ssafy.mapmates.service.RouteService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 내 여행 일정. 모두 로그인이 필요하고, 남의 일정은 볼 수도 고칠 수도 없다. */
@RestController
@RequestMapping("/api/plans")
@RequiredArgsConstructor
public class PlanController {
    private final PlanService planService;
    private final RouteService routeService;
    private final PlanCountries countries;

    @GetMapping("/countries")
    public List<PlanCountries.Country> countries(@LoginMember LoginUser user) {
        return countries.overseas();
    }

    /** B1 */
    @GetMapping
    public PageResponse<PlanSummaryResponse> list(@LoginMember LoginUser user,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return planService.list(user.id(), page, size);
    }

    /** B2 */
    @GetMapping("/{planId}")
    public PlanResponse get(@LoginMember LoginUser user, @PathVariable int planId) {
        return planService.get(user.id(), planId);
    }

    /** B3 */
    @PostMapping
    public PlanResponse create(@LoginMember LoginUser user, @Valid @RequestBody PlanRequest req) {
        return planService.create(user.id(), req);
    }

    /** B4 */
    @PutMapping("/{planId}")
    public PlanResponse update(@LoginMember LoginUser user, @PathVariable int planId,
            @Valid @RequestBody PlanRequest req) {
        return planService.update(user.id(), planId, req);
    }

    /** B5 */
    @DeleteMapping("/{planId}")
    public Map<String, Boolean> delete(@LoginMember LoginUser user, @PathVariable int planId) {
        planService.delete(user.id(), planId);
        return Map.of("deleted", true);
    }

    /** B6 장소 사이 경로. 로그인한 회원만 쓴다. */
    @PostMapping("/route")
    public RouteResponse route(@LoginMember LoginUser user, @Valid @RequestBody RouteRequest req) {
        return routeService.route(req);
    }
}
