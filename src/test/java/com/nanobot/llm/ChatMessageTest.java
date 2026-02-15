package com.nanobot.llm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for ChatMessage
 */
@DisplayName("ChatMessage Tests")
class ChatMessageTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("Should create system message using factory method")
    void testSystemMessage() {
        ChatMessage message = ChatMessage.system("You are a helpful assistant.");

        assertThat(message).isNotNull();
        assertThat(message.getRole()).isEqualTo(LLMProvider.ChatRole.SYSTEM);
        assertThat(message.getContent()).isEqualTo("You are a helpful assistant.");
    }

    @Test
    @DisplayName("Should create user message using factory method")
    void testUserMessage() {
        ChatMessage message = ChatMessage.user("Hello, AI!");

        assertThat(message).isNotNull();
        assertThat(message.getRole()).isEqualTo(LLMProvider.ChatRole.USER);
        assertThat(message.getContent()).isEqualTo("Hello, AI!");
    }

    @Test
    @DisplayName("Should create assistant message using factory method")
    void testAssistantMessage() {
        ChatMessage message = ChatMessage.assistant("I can help you with that.");

        assertThat(message).isNotNull();
        assertThat(message.getRole()).isEqualTo(LLMProvider.ChatRole.ASSISTANT);
        assertThat(message.getContent()).isEqualTo("I can help you with that.");
    }

    @Test
    @DisplayName("Should create tool message using factory method with name and result")
    void testToolMessageWithNameAndResult() {
        ChatMessage message = ChatMessage.tool("search", "Found 5 results");

        assertThat(message).isNotNull();
        assertThat(message.getRole()).isEqualTo(LLMProvider.ChatRole.TOOL);
        assertThat(message.getToolName()).isEqualTo("search");
        assertThat(message.getToolResult()).isEqualTo("Found 5 results");
    }

    @Test
    @DisplayName("Should create tool message using factory method with call ID")
    void testToolMessageWithCallId() {
        ChatMessage message = ChatMessage.tool("calculator", "call_123", "42");

        assertThat(message).isNotNull();
        assertThat(message.getRole()).isEqualTo(LLMProvider.ChatRole.TOOL);
        assertThat(message.getToolName()).isEqualTo("calculator");
        assertThat(message.getToolCallId()).isEqualTo("call_123");
        assertThat(message.getToolResult()).isEqualTo("42");
    }

    @Test
    @DisplayName("Should create message using builder")
    void testCreateUsingBuilder() {
        ChatMessage message = ChatMessage.builder()
                .role(LLMProvider.ChatRole.USER)
                .content("Test message")
                .metadata(Map.of("key", "value"))
                .build();

        assertThat(message).isNotNull();
        assertThat(message.getRole()).isEqualTo(LLMProvider.ChatRole.USER);
        assertThat(message.getContent()).isEqualTo("Test message");
        assertThat(message.getMetadata()).isNotNull();
        assertThat(message.getMetadata()).containsEntry("key", "value");
    }

    @Test
    @DisplayName("Should handle no-args constructor")
    void testNoArgsConstructor() {
        ChatMessage message = new ChatMessage();

        assertThat(message).isNotNull();
        assertThat(message.getRole()).isNull();
        assertThat(message.getContent()).isNull();
    }

    @Test
    @DisplayName("Should handle all-args constructor")
    void testAllArgsConstructor() {
        Map<String, Object> metadata = Map.of("key", "value");

        ChatMessage message = new ChatMessage(
                LLMProvider.ChatRole.ASSISTANT,
                "Response",
                "tool_name",
                "call_123",
                "tool_result",
                metadata
        );

        assertThat(message.getRole()).isEqualTo(LLMProvider.ChatRole.ASSISTANT);
        assertThat(message.getContent()).isEqualTo("Response");
        assertThat(message.getToolName()).isEqualTo("tool_name");
        assertThat(message.getToolCallId()).isEqualTo("call_123");
        assertThat(message.getToolResult()).isEqualTo("tool_result");
        assertThat(message.getMetadata()).isEqualTo(metadata);
    }

    @Test
    @DisplayName("Should support setters for all fields")
    void testSetters() {
        ChatMessage message = new ChatMessage();

        message.setRole(LLMProvider.ChatRole.SYSTEM);
        message.setContent("System prompt");
        message.setToolName("tool");
        message.setToolCallId("call_id");
        message.setToolResult("result");
        message.setMetadata(Map.of("custom", "data"));

        assertThat(message.getRole()).isEqualTo(LLMProvider.ChatRole.SYSTEM);
        assertThat(message.getContent()).isEqualTo("System prompt");
        assertThat(message.getToolName()).isEqualTo("tool");
        assertThat(message.getToolCallId()).isEqualTo("call_id");
        assertThat(message.getToolResult()).isEqualTo("result");
        assertThat(message.getMetadata()).containsEntry("custom", "data");
    }

    @Test
    @DisplayName("Should handle empty content")
    void testEmptyContent() {
        ChatMessage message = ChatMessage.user("");

        assertThat(message.getContent()).isEmpty();
    }

    @Test
    @DisplayName("Should handle null content")
    void testNullContent() {
        ChatMessage message = new ChatMessage();
        message.setRole(LLMProvider.ChatRole.USER);
        message.setContent(null);

        assertThat(message.getContent()).isNull();
    }

    @Test
    @DisplayName("Should handle all chat roles")
    void testAllChatRoles() {
        ChatMessage systemMsg = ChatMessage.system("System");
        ChatMessage userMsg = ChatMessage.user("User");
        ChatMessage assistantMsg = ChatMessage.assistant("Assistant");
        ChatMessage toolMsg = ChatMessage.tool("tool", "result");

        assertThat(systemMsg.getRole()).isEqualTo(LLMProvider.ChatRole.SYSTEM);
        assertThat(userMsg.getRole()).isEqualTo(LLMProvider.ChatRole.USER);
        assertThat(assistantMsg.getRole()).isEqualTo(LLMProvider.ChatRole.ASSISTANT);
        assertThat(toolMsg.getRole()).isEqualTo(LLMProvider.ChatRole.TOOL);
    }

    @Test
    @DisplayName("Should handle metadata correctly")
    void testMetadata() {
        Map<String, Object> metadata = Map.of(
                "timestamp", 12345L,
                "user", "test-user",
                "flags", List.of("urgent", "important")
        );

        ChatMessage message = ChatMessage.builder()
                .role(LLMProvider.ChatRole.USER)
                .content("Test")
                .metadata(metadata)
                .build();

        assertThat(message.getMetadata()).isEqualTo(metadata);
        assertThat(message.getMetadata()).containsEntry("timestamp", 12345L);
    }

    @Test
    @DisplayName("Should serialize to JSON")
    void testToJson() {
        ChatMessage message = ChatMessage.builder()
                .role(LLMProvider.ChatRole.USER)
                .content("Hello")
                .build();

        String json = message.toJson();

        assertThat(json).isNotNull();
        assertThat(json).contains("USER");
        assertThat(json).contains("Hello");
    }

    @Test
    @DisplayName("Should deserialize from JSON")
    void testFromJson() {
        String json = """
                {
                    "role": "USER",
                    "content": "Hello, AI!",
                    "tool_name": null,
                    "tool_call_id": null,
                    "tool_result": null
                }
                """;

        ChatMessage message = ChatMessage.fromJson(json);

        assertThat(message).isNotNull();
        assertThat(message.getRole()).isEqualTo(LLMProvider.ChatRole.USER);
        assertThat(message.getContent()).isEqualTo("Hello, AI!");
    }

    @Test
    @DisplayName("Should handle tool message fields")
    void testToolMessageFields() {
        ChatMessage message = ChatMessage.builder()
                .role(LLMProvider.ChatRole.TOOL)
                .toolName("web_search")
                .toolCallId("call_abc123")
                .toolResult("Search completed successfully")
                .build();

        assertThat(message.getToolName()).isEqualTo("web_search");
        assertThat(message.getToolCallId()).isEqualTo("call_abc123");
        assertThat(message.getToolResult()).isEqualTo("Search completed successfully");
    }

    @Test
    @DisplayName("Should handle null tool fields")
    void testNullToolFields() {
        ChatMessage message = ChatMessage.builder()
                .role(LLMProvider.ChatRole.TOOL)
                .build();

        assertThat(message.getToolName()).isNull();
        assertThat(message.getToolCallId()).isNull();
        assertThat(message.getToolResult()).isNull();
    }

    @Test
    @DisplayName("Should validate role equality")
    void testRoleEquality() {
        ChatMessage msg1 = ChatMessage.user("Hello");
        ChatMessage msg2 = ChatMessage.user("World");
        ChatMessage msg3 = ChatMessage.assistant("Hi");

        assertThat(msg1.getRole()).isEqualTo(msg2.getRole());
        assertThat(msg1.getRole()).isNotEqualTo(msg3.getRole());
    }

    @Test
    @DisplayName("Should handle content with special characters")
    void testSpecialCharacters() {
        String specialContent = "Hello! @user #hashtag https://example.com";

        ChatMessage message = ChatMessage.user(specialContent);

        assertThat(message.getContent()).isEqualTo(specialContent);
    }

    @Test
    @DisplayName("Should handle multiline content")
    void testMultilineContent() {
        String multiline = """
                Line 1
                Line 2
                Line 3
                """;

        ChatMessage message = ChatMessage.user(multiline);

        assertThat(message.getContent()).isEqualTo(multiline);
        assertThat(message.getContent()).contains("\n");
    }

    @Test
    @DisplayName("Should handle unicode content")
    void testUnicodeContent() {
        String unicode = "Hello 世界 🌍 Привет مرحبا";

        ChatMessage message = ChatMessage.user(unicode);

        assertThat(message.getContent()).isEqualTo(unicode);
    }

    @Test
    @DisplayName("Should handle very long content")
    void testVeryLongContent() {
        String longContent = "A".repeat(100000);

        ChatMessage message = ChatMessage.user(longContent);

        assertThat(message.getContent()).hasSize(100000);
    }

    @Test
    @DisplayName("Should handle JSON serialization with metadata")
    void testJsonSerializationWithMetadata() {
        ChatMessage message = ChatMessage.builder()
                .role(LLMProvider.ChatRole.USER)
                .content("Test")
                .metadata(Map.of("key", "value", "number", 42))
                .build();

        String json = message.toJson();

        assertThat(json).contains("metadata");
        assertThat(json).contains("key");
        assertThat(json).contains("value");
    }

    @Test
    @DisplayName("Should handle invalid JSON gracefully")
    void testInvalidJson() {
        assertThatThrownBy(() -> ChatMessage.fromJson("invalid json"))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    @DisplayName("Should verify ChatRole enum values")
    void testChatRoleEnum() {
        LLMProvider.ChatRole[] roles = LLMProvider.ChatRole.values();

        assertThat(roles).containsExactlyInAnyOrder(
                LLMProvider.ChatRole.SYSTEM,
                LLMProvider.ChatRole.USER,
                LLMProvider.ChatRole.ASSISTANT,
                LLMProvider.ChatRole.TOOL
        );
    }

    @Test
    @DisplayName("Should handle LLMProvider.ChatRole constants")
    void testChatRoleConstants() {
        assertThat(LLMProvider.ChatRole.SYSTEM.name()).isEqualTo("SYSTEM");
        assertThat(LLMProvider.ChatRole.USER.name()).isEqualTo("USER");
        assertThat(LLMProvider.ChatRole.ASSISTANT.name()).isEqualTo("ASSISTANT");
        assertThat(LLMProvider.ChatRole.TOOL.name()).isEqualTo("TOOL");
    }
}
