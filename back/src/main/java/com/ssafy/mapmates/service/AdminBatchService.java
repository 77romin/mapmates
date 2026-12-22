package com.ssafy.mapmates.service;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.ssafy.mapmates.batch.AdminBatchJob;
import com.ssafy.mapmates.batch.BatchRunner;
import com.ssafy.mapmates.batch.BatchRunner.Execution;
import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.common.PageResponse.Paging;
import com.ssafy.mapmates.dto.batch.BatchExecutionResponse;
import com.ssafy.mapmates.dto.batch.BatchJobResponse;

/** 관리자 배치 관리 (H3~H5, S24). 배치는 AdminBatchJob 을 구현한 빈을 모두 모은다. */
@Service
public class AdminBatchService {
    private final Map<String, AdminBatchJob> jobs;
    private final BatchRunner runner;

    public AdminBatchService(List<AdminBatchJob> jobs, BatchRunner runner) {
        this.jobs = jobs.stream().sorted(Comparator.comparing(AdminBatchJob::name))
                .collect(Collectors.toMap(AdminBatchJob::name, Function.identity(), (a, b) -> a, java.util.LinkedHashMap::new));
        this.runner = runner;
    }

    /** H3 배치 목록 (이름순) */
    public List<BatchJobResponse> jobs() {
        return jobs.values().stream()
                .map(j -> new BatchJobResponse(j.name(), j.description(), j.schedule(), runner.isRunning(j.name()),
                        toResponse(runner.last(j.name()))))
                .toList();
    }

    /** H4 실행 이력 (최신순) */
    public PageResponse<BatchExecutionResponse> executions(String jobName, Integer page, Integer size) {
        if (jobName != null && !jobName.isBlank()) find(jobName);
        Paging paging = Paging.of(page, size);
        List<Execution> all = runner.executions(jobName == null || jobName.isBlank() ? null : jobName);
        List<BatchExecutionResponse> items = all.stream().skip(paging.offset()).limit(paging.size()).map(AdminBatchService::toResponse).toList();
        return PageResponse.of(items, paging, all.size());
    }

    /** H5 직접 실행. 끝날 때까지 기다렸다가 결과를 준다. */
    public BatchExecutionResponse run(String jobName) {
        return toResponse(runner.runManual(find(jobName)));
    }

    private AdminBatchJob find(String jobName) {
        AdminBatchJob job = jobs.get(jobName);
        if (job == null) throw new ApiException(ErrorCode.BATCH_JOB_NOT_FOUND);
        return job;
    }

    private static BatchExecutionResponse toResponse(Execution e) {
        if (e == null) return null;
        return new BatchExecutionResponse(e.executionId(), e.jobName(), e.trigger().name(), e.status().name(),
                e.startedAt().toString(), e.endedAt().toString(), Duration.between(e.startedAt(), e.endedAt()).toMillis(),
                e.processed(), e.summary(), e.errorMessage());
    }
}
