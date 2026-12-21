package com.ssafy.mapmates.dto.mate;

/** 수락·거절·취소 결과 (D5, D7). */
public record ApplicationStatusResponse(int applicationId, String status) {
}
