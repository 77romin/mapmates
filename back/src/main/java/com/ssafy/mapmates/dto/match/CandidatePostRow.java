package com.ssafy.mapmates.dto.match;

import java.time.LocalDateTime;

import lombok.Data;

/** 후보 모집글과 모집자의 여행 성향. 내부용. */
@Data
public class CandidatePostRow {
    private int postId;
    private int planId;
    private int hostId;
    private String title;
    private String category;
    private String status;
    private LocalDateTime deadlineAtUtc;
    private String purpose;
    private String preferredGender;
    private Integer maxBudgetKrw;
    private String softPreferences;

    private String hostAccountStatus;
    private String hostNickname;
    private String hostProfileImageKey;
    private String hostGrade;
    private Integer hostPace;
    private String hostInterests;
    private String hostGender;
    private Integer hostBirthYear;
    private Boolean hostSmoking;
}
