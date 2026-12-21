package com.ssafy.mapmates.dto.report;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 신고 (G1). 평가 신고는 reviewId, 댓글 신고는 commentId 를 넣는다. applicationId 는 관련 동행이 있을 때만 넣는다. */
public record ReportRequest(
        @NotNull(message = "신고할 회원을 알려 주세요") Integer reportedId,
        @NotNull(message = "신고 대상 종류를 골라 주세요") ReportTargetType targetType,
        Integer applicationId,
        Integer reviewId,
        Integer commentId,
        @NotNull(message = "신고 사유를 골라 주세요") ReportReason reason,
        @Size(max = 1000, message = "설명은 1000자까지 쓸 수 있어요") String detail) {
}
