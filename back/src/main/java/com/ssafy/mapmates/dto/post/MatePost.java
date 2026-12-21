package com.ssafy.mapmates.dto.post;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Data;

/** mate_posts 한 줄과 목록·상세에 함께 쓰는 일정·작성자 정보. 내부용. */
@Data
public class MatePost {
    private Integer id;
    private int planId;
    private int memberId;
    private String title;
    private String content;
    private String category;
    private String purpose;
    private int capacity;
    private LocalDateTime deadlineAtUtc;
    private String preferredGender;
    private Integer maxBudgetKrw;
    private String softPreferences;
    private String openChatUrl;
    private String status;
    private String closeReason;
    private LocalDateTime createdAtUtc;

    // 조회 전용
    private String timeZone;
    private String currency;
    private LocalDate planStartDate;
    private String cityName;
    private String hostNickname;
    private String hostProfileImageKey;
    private String hostGrade;
    private String hostAccountStatus;
    private int commentCount;
}
