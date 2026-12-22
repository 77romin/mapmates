package com.ssafy.mapmates.llm;

/** LLM 을 부르지 못했다 (시간 초과, 연결 실패, 빈 응답). 걸린 시간을 함께 둔다. */
public class LlmException extends RuntimeException {
    private final long latencyMs;

    public LlmException(String message, long latencyMs, Throwable cause) {
        super(message, cause);
        this.latencyMs = latencyMs;
    }

    public long latencyMs() {
        return latencyMs;
    }
}
