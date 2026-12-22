package com.ssafy.mapmates.llm;

import java.time.Duration;

/**
 * LLM 한 번 부르기. 서비스는 이 인터페이스만 쓰고, 실제 모델(Spring AI)은 SpringAiLlmClient 가 맡는다.
 * 테스트는 이 빈을 가짜로 바꿔 끼운다.
 */
public interface LlmClient {
    /**
     * system·user 프롬프트로 한 번 부른다. timeout 안에 답이 없거나 호출이 실패하면 LlmException 을 던진다.
     */
    LlmReply call(String system, String user, double temperature, Duration timeout);
}
