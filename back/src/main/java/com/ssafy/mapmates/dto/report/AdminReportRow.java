package com.ssafy.mapmates.dto.report;

import java.time.LocalDateTime;

import lombok.Data;

/** 관리자 신고 목록의 한 줄. 내부용. */
@Data
public class AdminReportRow {
    private int id;
    private String targetType;
    private String reason;
    private String detail;
    private String status;
    private Integer applicationId;
    private Integer reviewId;
    private Integer commentId;
    private String commentContent;
    private String adminMemo;
    private Integer handledBy;
    private LocalDateTime createdAtUtc;
    private LocalDateTime handledAtUtc;

    private int reporterId;
    private String reporterNickname;
    private int reportedId;
    private String reportedNickname;
    private String reportedAccountStatus;
    private int reportedReportCount;
}
