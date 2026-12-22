package com.ssafy.mapmates.dto.batch;

/**
 * 배치 실행 한 번 (H4, H5). trigger 는 SCHEDULED(정해진 시각) 또는 MANUAL(관리자가 누름),
 * status 는 COMPLETED 또는 FAILED. 시각은 UTC(Z)다.
 */
public record BatchExecutionResponse(long executionId, String jobName, String trigger, String status, String startedAt,
        String endedAt, long durationMs, int processed, String summary, String errorMessage) {
}
