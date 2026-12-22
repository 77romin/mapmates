package com.ssafy.mapmates.dto.member;

import java.time.LocalDateTime;

import lombok.Data;

/** 차단 목록의 한 줄. 내부용. */
@Data
public class BlockedRow {
    private int memberId;
    private String nickname;
    private String profileImageKey;
    private String grade;
    private String accountStatus;
    private LocalDateTime createdAtUtc;
}
