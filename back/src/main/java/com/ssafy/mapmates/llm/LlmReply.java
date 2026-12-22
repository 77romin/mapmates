package com.ssafy.mapmates.llm;

/** LLM 응답 글과 사용량. 토큰 수를 모르면 0 이다. */
public record LlmReply(String text, int promptTokens, int completionTokens, long latencyMs) {
}
