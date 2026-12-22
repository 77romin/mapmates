package com.ssafy.mapmates.dto.mileage;

/** 내 마일리지 이력의 한 건 (F3). eventType 은 EARN 또는 CORRECTION. 시각은 한국 시각이다. */
public record MileageItemResponse(int ledgerId, Integer applicationId, String eventType, int amount, String reason, String createdAt) {
}
