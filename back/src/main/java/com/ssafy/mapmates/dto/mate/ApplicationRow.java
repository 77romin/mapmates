package com.ssafy.mapmates.dto.mate;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.Data;

/** 받은 요청·확정 동행 목록의 한 줄. 내부용. counterpart 는 목록을 보는 사람의 상대다. */
@Data
public class ApplicationRow {
    private int applicationId;
    private int postId;
    private String postTitle;
    private String status;
    /** 요청자가 남긴 말. 받은 요청 목록에서만 읽는다 */
    private String message;
    private LocalDateTime createdAtUtc;
    private String timeZone;
    private int hostId;

    private int counterpartId;
    private String counterpartNickname;
    private String counterpartProfileImageKey;
    private String counterpartGrade;
    private String counterpartStatus;

    private Integer matchResultId;
    private BigDecimal scoreFinal;

    private boolean hostDone;
    private boolean mateDone;
    private String openChatUrl;
    private boolean blocked;
    private boolean scheduleEnded;
    private Integer reviewId;
    private Integer reviewScore;
    private String reviewComment;
    private boolean myReviewed;
    private boolean reviewOpen;
}
