package com.ssafy.mapmates.dto.mate;

/** 완료 누르기 결과 (D8). 두 사람이 모두 누르면 status 가 COMPLETED 다. */
public record CompleteResponse(int applicationId, String status, boolean hostDone, boolean mateDone) {
}
