package com.ssafy.mapmates.dto.report;

/**
 * 관리자 신고 목록의 한 건 (H1). 댓글 신고는 commentContent 에 댓글 내용을 준다.
 * memo 는 관리자만 보는 처리 메모다 (D55). 시각은 한국 시각이다.
 */
public record AdminReportResponse(int reportId, String targetType, String reason, String detail, String status,
        String createdAt, Reporter reporter, Reported reported, Integer applicationId, Integer reviewId, Integer commentId,
        String commentContent, String memo, Integer handledBy, String handledAt) {

    public record Reporter(int memberId, String nickname) {
    }

    /** reportCount 는 이 회원이 지금까지 신고당한 횟수다 (D56). */
    public record Reported(int memberId, String nickname, String accountStatus, int reportCount) {
    }
}
