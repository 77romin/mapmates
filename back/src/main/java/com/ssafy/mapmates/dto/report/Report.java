package com.ssafy.mapmates.dto.report;

import lombok.Data;

/** reports 테이블에 넣을 값. 내부용. */
@Data
public class Report {
    private Integer id;
    private int reporterId;
    private int reportedId;
    private String targetType;
    private Integer applicationId;
    private Integer reviewId;
    private Integer commentId;
    private String reason;
    private String detail;
}
