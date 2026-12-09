package com.ssafy.mapmates.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.batch.BatchAdminService;
import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.AuthInterceptor;
import com.ssafy.mapmates.common.LoginUser;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;

/** 관리자 전용 API. 배치 작업 상태 확인과 수동 실행 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {
    private final BatchAdminService batchAdminService;

    @GetMapping("/batch/jobs")
    public List<Map<String, Object>> jobs(HttpServletRequest req) {
        requireAdmin(req);
        return batchAdminService.jobs();
    }

    @GetMapping("/batch/executions")
    public List<Map<String, Object>> executions(@RequestParam(required = false) String jobName,
            @RequestParam(defaultValue = "20") int size, HttpServletRequest req) {
        requireAdmin(req);
        return batchAdminService.executions(jobName, size);
    }

    @PostMapping("/batch/jobs/{jobName}/run")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, Object> run(@PathVariable String jobName, HttpServletRequest req) {
        requireAdmin(req);
        batchAdminService.runAsync(jobName);
        return Map.of("jobName", jobName, "message", "실행을 시작했습니다.");
    }

    private static void requireAdmin(HttpServletRequest req) {
        LoginUser user = AuthInterceptor.require(req);
        if (!user.isAdmin()) throw ApiException.forbidden("관리자만 사용할 수 있습니다.");
    }
}
