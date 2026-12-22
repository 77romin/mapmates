package com.ssafy.mapmates.dto.batch;

/** 배치 하나 (H3). lastExecution 은 서버를 켠 뒤 한 번도 안 돌았으면 null. */
public record BatchJobResponse(String name, String description, String schedule, boolean running,
        BatchExecutionResponse lastExecution) {
}
