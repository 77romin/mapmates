package com.ssafy.mapmates.dto.plan;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Data;

/** plans 테이블 한 줄. 내부용이라 컨트롤러 밖으로 내보내지 않는다. */
@Data
public class Plan {
    private Integer id;
    private int memberId;
    private String title;
    private LocalDate startDate;
    private LocalDate endDate;
    private String memo;
    private Integer cityId;
    private String countryCode;
    private Integer areaCode;
    private Integer siGunGuCode;
    private String timeZone;
    private String currency;
    private int version;
    private LocalDateTime createdAtUtc;

    /** 조회할 때만 채운다. 이 일정에 붙은 모집글 ID. */
    private Integer postId;
}
