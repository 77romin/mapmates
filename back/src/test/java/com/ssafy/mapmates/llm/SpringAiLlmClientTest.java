package com.ssafy.mapmates.llm;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.sun.net.httpserver.HttpServer;

/**
 * 진짜 Spring AI OpenAiChatModel 로 가짜 OpenAI 호환 서버를 부른다.
 * 다른 테스트는 LlmClient 를 통째로 바꿔서, 옵션 변환 같은 Spring AI 쪽 문제를 못 잡는다 (#37 리뷰).
 */
@SpringBootTest
@ActiveProfiles("test")
class SpringAiLlmClientTest {
    static final AtomicReference<String> lastBody = new AtomicReference<>();
    static final HttpServer server = start();

    static HttpServer start() {
        try {
            HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            s.createContext("/", exchange -> {
                lastBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] out = """
                        {"id":"chatcmpl-1","object":"chat.completion","created":1,"model":"gpt-6-luna",
                         "choices":[{"index":0,"message":{"role":"assistant","content":"{\\"ok\\":true}"},"finish_reason":"stop"}],
                         "usage":{"prompt_tokens":11,"completion_tokens":5,"total_tokens":16}}
                        """.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, out.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(out);
                }
            });
            s.start();
            return s;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void llm(DynamicPropertyRegistry r) {
        r.add("spring.ai.openai.base-url", () -> "http://127.0.0.1:" + server.getAddress().getPort() + "/v1");
        r.add("spring.ai.openai.api-key", () -> "test-key");
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    @Autowired
    SpringAiLlmClient client;

    @Test
    void 설정의_모델과_reasoning_effort_에_temperature_를_얹어_부르고_답과_토큰을_돌려준다() {
        LlmReply reply = client.call("시스템", "사용자", 0.2, Duration.ofSeconds(5));

        assertThat(reply.text()).isEqualTo("{\"ok\":true}");
        assertThat(reply.promptTokens()).isEqualTo(11);
        assertThat(reply.completionTokens()).isEqualTo(5);
        String body = lastBody.get();
        assertThat(body).contains("\"model\":\"gpt-6-luna\"").contains("\"temperature\":0.2").contains("\"reasoning_effort\":\"none\"");
    }
}
