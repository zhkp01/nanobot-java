package com.nanobot.llm;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * LLM response
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LLMResponse {

    /**
     * The generated content
     */
    @JsonProperty("content")
    private String content;

    /**
     * The provider that generated this response
     */
    @JsonProperty("provider")
    private String provider;

    /**
     * The model used
     */
    @JsonProperty("model")
    private String model;

    /**
     * Number of tokens in the response
     */
    @JsonProperty("tokens_used")
    private int tokensUsed;

    /**
     * Number of tokens in the input
     */
    @JsonProperty("prompt_tokens")
    private int promptTokens;

    /**
     * Number of tokens in the output
     */
    @JsonProperty("completion_tokens")
    private int completionTokens;

    /**
     * Reason for completion (stop, length, content_filter, etc.)
     */
    @JsonProperty("finish_reason")
    private String finishReason;

    /**
     * Tool calls made by the LLM
     */
    @JsonProperty("tool_calls")
    private List<ToolCall> toolCalls;

    /**
     * Time taken to generate the response
     */
    @JsonProperty("duration")
    private Duration duration;

    /**
     * Raw response data
     */
    @JsonProperty("raw")
    private Map<String, Object> raw;

    /**
     * Error message if the request failed
     */
    @JsonProperty("error")
    private String error;

    /**
     * Check if the response is successful
     */
    public boolean isSuccess() {
        return error == null && content != null;
    }

    /**
     * Check if the response has tool calls
     */
    public boolean hasToolCalls() {
        return toolCalls != null && !toolCalls.isEmpty();
    }

    /**
     * Tool call representation
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ToolCall {
        /**
         * Tool call ID
         */
        @JsonProperty("id")
        private String id;

        /**
         * Name of the function/tool to call
         */
        @JsonProperty("name")
        private String name;

        /**
         * Arguments as JSON string
         */
        @JsonProperty("arguments")
        private String arguments;

        /**
         * Parsed arguments as map
         */
        @JsonProperty("arguments_map")
        private Map<String, Object> argumentsMap;
    }

    /**
     * Create a successful response
     */
    public static LLMResponse success(String content, String provider, String model) {
        return LLMResponse.builder()
                .content(content)
                .provider(provider)
                .model(model)
                .finishReason("stop")
                .build();
    }

    /**
     * Create an error response
     */
    public static LLMResponse error(String error, String provider) {
        return LLMResponse.builder()
                .error(error)
                .provider(provider)
                .finishReason("error")
                .build();
    }
}
