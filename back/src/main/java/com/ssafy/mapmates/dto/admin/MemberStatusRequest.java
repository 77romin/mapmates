package com.ssafy.mapmates.dto.admin;

import jakarta.validation.constraints.NotNull;

/** 계정 정지·해제 (H10). reportId 는 이 정지의 근거가 된 신고로, 함께 보내면 그 신고를 처리 완료로 바꾼다. */
public record MemberStatusRequest(@NotNull(message = "status 를 보내 주세요") Status status, Integer reportId) {
    public enum Status {
        ACTIVE, SUSPENDED
    }
}
