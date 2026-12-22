package com.ssafy.mapmates.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.dto.batch.BatchExecutionResponse;
import com.ssafy.mapmates.dto.batch.BatchJobResponse;
import com.ssafy.mapmates.service.AdminBatchService;

import lombok.RequiredArgsConstructor;

/** 관리자 배치 관리 (S24). 관리자만. */
@RestController
@RequestMapping("/api/admin/batch")
@RequiredArgsConstructor
public class AdminBatchController {
    private final AdminBatchService adminBatchService;

    /** H3 */
    @GetMapping("/jobs")
    public List<BatchJobResponse> jobs(@LoginMember(admin = true) LoginUser admin) {
        return adminBatchService.jobs();
    }

    /** H4 */
    @GetMapping("/executions")
    public PageResponse<BatchExecutionResponse> executions(@LoginMember(admin = true) LoginUser admin,
            @RequestParam(required = false) String jobName,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return adminBatchService.executions(jobName, page, size);
    }

    /** H5 */
    @PostMapping("/jobs/{jobName}/run")
    public BatchExecutionResponse run(@LoginMember(admin = true) LoginUser admin, @PathVariable String jobName) {
        return adminBatchService.run(jobName);
    }
}
