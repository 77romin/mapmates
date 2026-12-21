package com.ssafy.mapmates.dto.mate;

import lombok.Data;

/** 수락·취소·완료를 판단할 때 읽는 요청 한 건과 모집글·요청자 정보. 내부용. */
@Data
public class ApplicationState {
    private int id;
    private int postId;
    private int planId;
    private int hostId;
    private int applicantId;
    private String status;
    private boolean hostDone;
    private boolean mateDone;
    private String postStatus;
    private boolean deadlinePassed;
    private String preferredGender;
    private Integer maxBudgetKrw;
    private String applicantStatus;
    private String applicantGender;

    public boolean isParticipant(int memberId) {
        return memberId == hostId || memberId == applicantId;
    }
}
