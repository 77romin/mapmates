package com.ssafy.mapmates.dto.match;

import java.util.List;

import jakarta.validation.constraints.Size;

/** 추천 이유 설명 (E3). resultIds 를 비우면 상위 3개를 설명한다. */
public record ExplanationRequest(@Size(max = 20, message = "한 번에 20개까지 설명할 수 있어요") List<Integer> resultIds) {
}
