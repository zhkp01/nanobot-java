package com.nanobot.llm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for LLMResponse
 */
@DisplayName("LLMResponse Tests")
class LLMResponseTest {

    @Test
    @DisplayName("Should create successful response using factory method")
    void testCreateSuccessResponse() {
        LLMResponse response = LLMResponse.success(
                "Hello, world!",
                "openai",
                "gpt-4"
        );

        assertThat(response).isNotNull();
        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getContent()).isEqualTo("Hello, world!");
        assertThat(response.getProvider()).isEqualTo("openai");
        assertThat(response.getModel()).isEqualTo("gpt-4");
        assertThat(response.getFinishReason()).isEqualTo("stop");
    }

    @Test
    @DisplayName("Should create error response using factory method")
    void testCreateErrorResponse() {
        LLMResponse response = LLMResponse.error(
                "API rate limit exceeded",
                "openai"
        );

        assertThat(response).isNotNull();
        assertThat(response.isSuccess()).isFalse();
        assertThat(response.getError()).isEqualTo("API rate limit exceeded");
        assertThat(response.getProvider()).isEqualTo("openai");
        assertThat(response.getFinishReason()).isEqualTo("error");
    }

    @Test
    @DisplayName("Should create response using builder")
    void testCreateUsingBuilder() {
        LLMResponse response = LLMResponse.builder()
                .content("Generated text")
                .provider("anthropic")
                .model("claude-3")
                .tokensUsed(100)
                .promptTokens(50)
                .completionTokens(50)
                .finishReason("stop")
                .duration(Duration.ofSeconds(2))
                .build();

        assertThat(response).isNotNull();
        assertThat(response.getContent()).isEqualTo("Generated text");
        assertThat(response.getProvider()).isEqualTo("anthropic");
        assertThat(response.getModel()).isEqualTo("claude-3");
        assertThat(response.getTokensUsed()).isEqualTo(100);
        assertThat(response.getDuration().getSeconds()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should handle no-args constructor")
    void testNoArgsConstructor() {
        LLMResponse response = new LLMResponse();

        assertThat(response).isNotNull();
        assertThat(response.getContent()).isNull();
        assertThat(response.getProvider()).isNull();
        assertThat(response.getSuccess()).isFalse();
    }

    @Test
    @DisplayName("Should handle all-args constructor")
    void testAllArgsConstructor() {
        List<LLMResponse.ToolCall> toolCalls = List.of(
                new LLMResponse.ToolCall("call_1", "tool1", "{\"arg\":\"value\"}", null)
        );
        Map<String, Object> raw = Map.of("raw_key", "raw_value");

        LLMResponse response = new LLMResponse(
                "Content",
                "openai",
                "gpt-4",
                200,
                100,
                100,
                "stop",
                toolCalls,
                Duration.ofSeconds(3),
                raw,
                null
        );

        assertThat(response.getContent()).isEqualTo("Content");
        assertThat(response.getProvider()).isEqualTo("openai");
        assertThat(response.getModel()).isEqualTo("gpt-4");
        assertThat(response.getTokensUsed()).isEqualTo(200);
        assertThat(response.getFinishReason()).isEqualTo("stop");
        assertThat(response.hasToolCalls()).isTrue();
        assertThat(response.getToolCalls()).hasSize(1);
        assertThat(response.getRaw()).isEqualTo(raw);
    }

    @Test
    @DisplayName("Should support setters for all fields")
    void testSetters() {
        LLMResponse response = new LLMResponse();

        response.setContent("Updated content");
        response.setProvider("deepseek");
        response.setModel("deepseek-chat");
        response.setTokensUsed(150);
        response.setPromptTokens(75);
        response.setCompletionTokens(75);
        response.setFinishReason("length");
        response.setError("Error message");

        assertThat(response.getContent()).isEqualTo("Updated content");
        assertThat(response.getProvider()).isEqualTo("deepseek");
        assertThat(response.getModel()).isEqualTo("deepseek-chat");
        assertThat(response.getTokensUsed()).isEqualTo(150);
        assertThat(response.getFinishReason()).isEqualTo("length");
        assertThat(response.getError()).isEqualTo("Error message");
    }

    @Test
    @DisplayName("Should check if response is successful")
    void testIsSuccess() {
        LLMResponse success = LLMResponse.success("OK", "openai", "gpt-4");
        LLMResponse error = LLMResponse.error("Failed", "openai");
        LLMResponse nullContent = LLMResponse.builder()
                .provider("openai")
                .content(null)
                .error(null)
                .build();

        assertThat(success.isSuccess()).isTrue();
        assertThat(error.isSuccess()).isFalse();
        assertThat(nullContent.isSuccess()).isFalse();
    }

    @Test
    @DisplayName("Should check if response has tool calls")
    void testHasToolCalls() {
        List<LLMResponse.ToolCall> toolCalls = List.of(
                new LLMResponse.ToolCall("call_1", "search", "{}", null),
                new LLMResponse.ToolCall("call_2", "calculate", "{}", null)
        );

        LLMResponse withTools = LLMResponse.builder()
                .content("Response")
                .provider("openai")
                .toolCalls(toolCalls)
                .build();

        LLMResponse withoutTools = LLMResponse.builder()
                .content("Response")
                .provider("openai")
                .build();

        LLMResponse emptyTools = LLMResponse.builder()
                .content("Response")
                .provider("openai")
                .toolCalls(List.of())
                .build();

        assertThat(withTools.hasToolCalls()).isTrue();
        assertThat(withTools.getToolCalls()).hasSize(2);
        assertThat(withoutTools.hasToolCalls()).isFalse();
        assertThat(emptyTools.hasToolCalls()).isFalse();
    }

    @Test
    @DisplayName("Should handle ToolCall builder")
    void testToolCallBuilder() {
        LLMResponse.ToolCall toolCall = LLMResponse.ToolCall.builder()
                .id("call_abc123")
                .name("web_search")
                .arguments("{\"query\":\"test\"}")
                .argumentsMap(Map.of("query", "test"))
                .build();

        assertThat(toolCall.getId()).isEqualTo("call_abc123");
        assertThat(toolCall.getName()).isEqualTo("web_search");
        assertThat(toolCall.getArguments()).isEqualTo("{\"query\":\"test\"}");
        assertThat(toolCall.getArgumentsMap()).containsEntry("query", "test");
    }

    @Test
    @DisplayName("Should handle ToolCall no-args constructor")
    void testToolCallNoArgsConstructor() {
        LLMResponse.ToolCall toolCall = new LLMResponse.ToolCall();

        assertThat(toolCall).isNotNull();
        assertThat(toolCall.getId()).isNull();
        assertThat(toolCall.getName()).isNull();
        assertThat(toolCall.getArguments()).isNull();
    }

    @Test
    @DisplayName("Should handle ToolCall all-args constructor")
    void testToolCallAllArgsConstructor() {
        Map<String, Object> argsMap = Map.of("param1", "value1", "param2", 42);

        LLMResponse.ToolCall toolCall = new LLMResponse.ToolCall(
                "call_xyz",
                "execute",
                "{\"param1\":\"value1\",\"param2\":42}",
                argsMap
        );

        assertThat(toolCall.getId()).isEqualTo("call_xyz");
        assertThat(toolCall.getName()).isEqualTo("execute");
        assertThat(toolCall.getArguments()).contains("param1");
        assertThat(toolCall.getArgumentsMap()).isEqualTo(argsMap);
    }

    @Test
    @DisplayName("Should handle ToolCall setters")
    void testToolCallSetters() {
        LLMResponse.ToolCall toolCall = new LLMResponse.ToolCall();

        toolCall.setId("new_id");
        toolCall.setName("new_tool");
        toolCall.setArguments("new_args");
        toolCall.setArgumentsMap(Map.of("key", "value"));

        assertThat(toolCall.getId()).isEqualTo("new_id");
        assertThat(toolCall.getName()).isEqualTo("new_tool");
        assertThat(toolCall.getArguments()).isEqualTo("new_args");
        assertThat(toolCall.getArgumentsMap()).containsEntry("key", "value");
    }

    @Test
    @DisplayName("Should handle empty content")
    void testEmptyContent() {
        LLMResponse response = LLMResponse.success("", "openai", "gpt-4");

        assertThat(response.getContent()).isEmpty();
        assertThat(response.isSuccess()).isTrue();
    }

    @Test
    @DisplayName("Should handle null content")
    void testNullContent() {
        LLMResponse response = LLMResponse.builder()
                .provider("openai")
                .content(null)
                .error(null)
                .build();

        assertThat(response.isSuccess()).isFalse();
    }

    @Test
    @DisplayName("Should handle duration")
    void testDuration() {
        LLMResponse response = LLMResponse.builder()
                .content("Response")
                .provider("openai")
                .duration(Duration.ofMillis(1234))
                .build();

        assertThat(response.getDuration()).isNotNull();
        assertThat(response.getDuration().toMillis()).isEqualTo(1234);
    }

    @Test
    @DisplayName("Should handle raw data")
    void testRawData() {
        Map<String, Object> raw = Map.of(
                "raw1", "value1",
                "raw2", 123,
                "raw3", true
        );

        LLMResponse response = LLMResponse.builder()
                .content("Response")
                .provider("openai")
                .raw(raw)
                .build();

        assertThat(response.getRaw()).isEqualTo(raw);
        assertThat(response.getRaw()).containsEntry("raw1", "value1");
    }

    @Test
    @DisplayName("Should handle finish reasons")
    void testFinishReasons() {
        String[] reasons = {"stop", "length", "content_filter", "tool_calls", "error"};

        for (String reason : reasons) {
            LLMResponse response = LLMResponse.builder()
                    .content("Response")
                    .provider("openai")
                    .finishReason(reason)
                    .build();

            assertThat(response.getFinishReason()).isEqualTo(reason);
        }
    }

    @Test
    @DisplayName("Should handle token counts")
    void testTokenCounts() {
        LLMResponse response = LLMResponse.builder()
                .content("Response")
                .provider("openai")
                .tokensUsed(300)
                .promptTokens(100)
                .completionTokens(200)
                .build();

        assertThat(response.getTokensUsed()).isEqualTo(300);
        assertThat(response.getPromptTokens()).isEqualTo(100);
        assertThat(response.getCompletionTokens()).isEqualTo(200);
        assertThat(response.getPromptTokens() + response.getCompletionTokens())
                .isEqualTo(response.getTokensUsed());
    }

    @Test
    @DisplayName("Should handle zero token counts")
    void testZeroTokenCounts() {
        LLMResponse response = LLMResponse.builder()
                .content("Response")
                .provider("openai")
                .tokensUsed(0)
                .promptTokens(0)
                .completionTokens(0)
                .build();

        assertThat(response.getTokensUsed()).isEqualTo(0);
        assertThat(response.getPromptTokens()).isEqualTo(0);
        assertThat(response.getCompletionTokens()).isEqualTo(0);
    }

    @Test
    @DisplayName("Should handle multiple tool calls")
    void testMultipleToolCalls() {
        List<LLMResponse.ToolCall> toolCalls = List.of(
                LLMResponse.ToolCall.builder()
                        .id("call_1")
                        .name("search")
                        .arguments("{\"q\":\"java\"}")
                        .build(),
                LLMResponse.ToolCall.builder()
                        .id("call_2")
                        .name("calculate")
                        .arguments("{\"expr\":\"2+2\"}")
                        .build(),
                LLMResponse.ToolCall.builder()
                        .id("call_3")
                        .name("fetch")
                        .arguments("{\"url\":\"https://example.com\"}")
                        .build()
        );

        LLMResponse response = LLMResponse.builder()
                .content("Processing tools")
                .provider("openai")
                .toolCalls(toolCalls)
                .build();

        assertThat(response.hasToolCalls()).isTrue();
        assertThat(response.getToolCalls()).hasSize(3);
        assertThat(response.getToolCalls().get(0).getName()).isEqualTo("search");
        assertThat(response.getToolCalls().get(1).getName()).isEqualTo("calculate");
        assertThat(response.getToolCalls().get(2).getName()).isEqualTo("fetch");
    }

    @Test
    @DisplayName("Should serialize to JSON")
    void testToJson() {
        LLMResponse response = LLMResponse.success(
                "Hello, world!",
                "openai",
                "gpt-4"
        );

        String json = response.toJson();

        assertThat(json).isNotNull();
        assertThat(json).contains("Hello, world!");
        assertThat(json).contains("openai");
        assertThat(json).contains("gpt-4");
    }

    @Test
    @DisplayName("Should deserialize from JSON")
    void testFromJson() {
        String json = """
                {
                    "content": "Response",
                    "provider": "anthropic",
                    "model": "claude-3",
                    "tokens_used": 150,
                    "finish_reason": "stop"
                }
                """;

        LLMResponse response = LLMResponse.fromJson(json);

        assertThat(response).isNotNull();
        assertThat(response.getContent()).isEqualTo("Response");
        assertThat(response.getProvider()).isEqualTo("anthropic");
        assertThat(response.getModel()).isEqualTo("claude-3");
        assertThat(response.getTokensUsed()).isEqualTo(150);
    }

    @Test
    @DisplayName("Should handle different providers")
    void testDifferentProviders() {
        String[] providers = {"openai", "anthropic", "mistral", "deepseek", "cohere"};

        for (String provider : providers) {
            LLMResponse response = LLMResponse.success("OK", provider, "model");
            assertThat(response.getProvider()).isEqualTo(provider);
        }
    }

    @Test
    @DisplayName("Should handle error with content")
    void testErrorWithContent() {
        LLMResponse response = LLMResponse.builder()
                .content("Partial content")
                .provider("openai")
                .error("API error")
                .finishReason("error")
                .build();

        assertThat(response.isSuccess()).isFalse();
        assertThat(response.getContent()).isEqualTo("Partial content");
        assertThat(response.getError()).isEqualTo("API error");
    }

    @Test
    @DisplayName("Should handle success with tool calls")
    void testSuccessWithToolCalls() {
        List<LLMResponse.ToolCall> toolCalls = List.of(
                new LLMResponse.ToolCall("call_1", "tool", "{}", null)
        );

        LLMResponse response = LLMResponse.builder()
                .content("I'll use the tool")
                .provider("openai")
                .toolCalls(toolCalls)
                .build();

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.hasToolCalls()).isTrue();
        assertThat(response.getFinishReason()).isNull();
    }
}
