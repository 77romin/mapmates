package com.ssafy.mapmates.llm;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;

/**
 * Spring AI ChatModel 로 LLM 을 부른다 (SSAFY GMS, OpenAI 호환). 모델·주소·키는 spring.ai.openai.* 설정을 따른다.
 * 정해진 시간 안에 답이 없으면 기다리지 않고 LlmException 을 던진다. 부른 쪽이 템플릿이나 폼으로 대신한다.
 */
@Component
public class SpringAiLlmClient implements LlmClient {
    private final ChatModel chatModel;
    // 가상 스레드라 기다리는 호출이 많아도 스레드를 아끼지 않아도 된다
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    private final boolean keySet;

    public SpringAiLlmClient(ChatModel chatModel, @Value("${spring.ai.openai.api-key:not-set}") String apiKey) {
        this.chatModel = chatModel;
        this.keySet = !apiKey.isBlank() && !"not-set".equals(apiKey);
    }

    @Override
    public LlmReply call(String system, String user, double temperature, Duration timeout) {
        // 키가 없으면 부르지 않는다. 조건 뽑기는 폼 안내, 이유 설명은 템플릿으로 간다
        if (!keySet) throw new LlmException("LLM 키가 설정되지 않았어요", 0, null);
        // 기본 옵션(모델, reasoning-effort)에서 시작해 temperature 만 바꾼다.
        // ChatOptions.builder() 로 새로 만들면 OpenAiChatModel 이 OpenAiChatOptions 로 바꾸다 ClassCastException 이 난다
        Prompt prompt = new Prompt(List.of(new SystemMessage(system), new UserMessage(user)),
                chatModel.getOptions().mutate().temperature(temperature).build());
        long started = System.nanoTime();
        CompletableFuture<ChatResponse> future = CompletableFuture.supplyAsync(() -> chatModel.call(prompt), executor);
        try {
            ChatResponse response = future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            long latency = elapsed(started);
            String text = response == null || response.getResult() == null ? null : response.getResult().getOutput().getText();
            if (text == null || text.isBlank()) throw new LlmException("LLM 이 빈 응답을 줬어요", latency, null);
            Usage usage = response.getMetadata() == null ? null : response.getMetadata().getUsage();
            return new LlmReply(text, tokens(usage == null ? null : usage.getPromptTokens()),
                    tokens(usage == null ? null : usage.getCompletionTokens()), latency);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new LlmException("LLM 응답이 " + timeout.toSeconds() + "초 안에 오지 않았어요", elapsed(started), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("LLM 호출이 중단됐어요", elapsed(started), e);
        } catch (ExecutionException e) {
            throw new LlmException("LLM 호출이 실패했어요", elapsed(started), e.getCause());
        }
    }

    private static long elapsed(long started) {
        return (System.nanoTime() - started) / 1_000_000;
    }

    private static int tokens(Integer value) {
        return value == null ? 0 : value;
    }

    @PreDestroy
    void close() {
        executor.shutdownNow();
    }
}
