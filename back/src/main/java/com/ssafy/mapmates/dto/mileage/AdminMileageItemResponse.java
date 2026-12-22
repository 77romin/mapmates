package com.ssafy.mapmates.dto.mileage;

/** 관리자 마일리지 이력의 한 건 (H9). 시각은 한국 시각이다. */
public record AdminMileageItemResponse(int ledgerId, int memberId, String nickname, Integer applicationId, String eventType,
        int amount, String reason, String createdAt) {
}
