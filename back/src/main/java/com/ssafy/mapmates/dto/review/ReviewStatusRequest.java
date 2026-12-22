package com.ssafy.mapmates.dto.review;

import jakarta.validation.constraints.NotNull;

/** 평가 숨김·다시 보이기 (H7). */
public record ReviewStatusRequest(@NotNull(message = "status 를 보내 주세요") ReviewStatus status) {
}
