package com.ssafy.mapmates.dto.report;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 신고 처리 상태 변경 (H2). memo 를 보내면 처리 메모를 바꾸고, 보내지 않으면 그대로 둔다. */
public record HandleReportRequest(
        @NotNull(message = "처리 상태를 알려 주세요") ReportStatus status,
        @Size(max = 500, message = "메모는 500자까지 쓸 수 있어요") String memo) {
}
