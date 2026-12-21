package com.ssafy.mapmates.dto.member;

import java.math.BigDecimal;
import java.time.LocalTime;

import lombok.Data;

/** members 테이블 매핑용 내부 객체. 컨트롤러 밖으로 내보내지 않는다. */
@Data
public class Member {
    public static final String ACTIVE = "ACTIVE";
    public static final String SUSPENDED = "SUSPENDED";
    public static final String WITHDRAWN = "WITHDRAWN";

    private Integer id;
    private String email;
    private String passwordHash;
    private String nickname;
    private String role;
    private String profileImageKey;
    private String aboutMe;
    private String gender;
    private Integer birthYear;
    private String accountStatus;
    private Integer pace;
    /** JSON 배열 문자열. 예: ["FOOD", "CAFE"] */
    private String interests;
    private LocalTime preferredStartTime;
    private Boolean smoking;
    private int reviewCount;
    private BigDecimal adjustedScore;
    private String grade;
    private int totalMileage;
}
