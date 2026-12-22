package com.ssafy.mapmates.dto.match;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 문장에서 조건 뽑기 (E1). timeZone 은 "다음 주 토요일" 같은 말의 기준이 되는 사용자 시간대다. 비우면 Asia/Seoul. */
public record CriteriaExtractRequest(
        @NotBlank(message = "찾는 동행을 문장으로 적어 주세요") @Size(max = 500, message = "문장은 500자까지 적을 수 있어요") String queryText,
        String timeZone) {
}
