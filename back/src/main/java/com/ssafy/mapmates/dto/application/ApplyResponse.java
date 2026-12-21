package com.ssafy.mapmates.dto.application;

/** 동행 요청 결과 (D1)·취소 결과 (D3). */
public record ApplyResponse(int applicationId, String status) {
}
