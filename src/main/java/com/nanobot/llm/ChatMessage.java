package com.nanobot.llm;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Chat message for LLM interaction
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ChatMessage {

    /**
     * Message role (system, user, assistant, tool)
     */
    @JsonProperty("role")
    private LLMProvider.ChatRole role;

    /**
     * Message content
     */
    @JsonProperty("content")
    private String content;

    /**
     * Name of the tool that was called (for tool messages)
     */
    @JsonProperty("tool_name")
    private String toolName;

    /**
     * Tool call ID (for tool messages)
     */
    @JsonProperty("tool_call_id")
    private String toolCallId;

    /**
     * Tool result (for tool messages)
     */
    @JsonProperty("tool_result")
    private String toolResult;

    /**
     * Additional metadata
     */
    @JsonProperty("metadata")
    private Object metadata;

    /**
     * Create a system message
     */
    public static ChatMessage system(String content) {
        return ChatMessage.builder()
                .role(LLMProvider.ChatRole.SYSTEM)
                .content(content)
                .build();
    }

    /**
     * Create a user message
     */
    public static ChatMessage user(String content) {
        return ChatMessage.builder()
                .role(LLMProvider.ChatRole.USER)
                .content(content)
                .build();
    }

    /**
     * Create an assistant message
     */
    public static ChatMessage assistant(String content) {
        return ChatMessage.builder()
                .role(LLMProvider.ChatRole.ASSISTANT)
                .content(content)
                .build();
    }

    /**
     * Create a tool message
     */
    public static ChatMessage tool(String toolName, String toolResult) {
        return ChatMessage.builder()
                .role(LLMProvider.ChatRole.TOOL)
                .toolName(toolName)
                .toolResult(toolResult)
                .build();
    }

    /**
     * Create a tool message with call ID
     */
    public static ChatMessage tool(String toolName, String toolCallId, String toolResult) {
        return ChatMessage.builder()
                .role(LLMProvider.ChatRole.TOOL)
                .toolName(toolName)
                .toolCallId(toolCallId)
                .toolResult(toolResult)
                .build();
    }
}
