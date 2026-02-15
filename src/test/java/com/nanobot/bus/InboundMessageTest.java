package com.nanobot.bus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for InboundMessage
 */
@DisplayName("InboundMessage Tests")
class InboundMessageTest {

    private static final String CHANNEL = "telegram";
    private static final String SENDER_ID = "user123";
    private static final String CHAT_ID = "chat456";
    private static final String CONTENT = "Hello, Nanobot!";

    @Test
    @DisplayName("Should create inbound message using builder")
    void testCreateUsingBuilder() {
        InboundMessage message = InboundMessage.builder()
                .id("msg1")
                .channel(CHANNEL)
                .senderId(SENDER_ID)
                .senderName("TestUser")
                .chatId(CHAT_ID)
                .content(CONTENT)
                .type("text")
                .attachments(new HashMap<>())
                .metadata(new HashMap<>())
                .timestamp(Instant.now())
                .build();

        assertThat(message).isNotNull();
        assertThat(message.getId()).isEqualTo("msg1");
        assertThat(message.getChannel()).isEqualTo(CHANNEL);
        assertThat(message.getSenderId()).isEqualTo(SENDER_ID);
        assertThat(message.getContent()).isEqualTo(CONTENT);
        assertThat(message.getType()).isEqualTo("text");
    }

    @Test
    @DisplayName("Should create inbound message using factory method")
    void testCreateUsingFactoryMethod() {
        InboundMessage message = InboundMessage.create(CHANNEL, SENDER_ID, CHAT_ID, CONTENT);

        assertThat(message).isNotNull();
        assertThat(message.getChannel()).isEqualTo(CHANNEL);
        assertThat(message.getSenderId()).isEqualTo(SENDER_ID);
        assertThat(message.getChatId()).isEqualTo(CHAT_ID);
        assertThat(message.getContent()).isEqualTo(CONTENT);
        assertThat(message.getType()).isEqualTo("text");
        assertThat(message.getTimestamp()).isNotNull();
        assertThat(message.getId()).isNotEmpty();
    }

    @Test
    @DisplayName("Should create command message using factory method")
    void testCreateCommandMessage() {
        InboundMessage message = InboundMessage.command(CHANNEL, SENDER_ID, CHAT_ID, "/help");

        assertThat(message).isNotNull();
        assertThat(message.getChannel()).isEqualTo(CHANNEL);
        assertThat(message.getContent()).isEqualTo("/help");
        assertThat(message.getType()).isEqualTo("command");
    }

    @Test
    @DisplayName("Should handle attachments correctly")
    void testWithAttachments() {
        Map<String, Object> attachments = new HashMap<>();
        attachments.put("type", "image");
        attachments.put("url", "https://example.com/image.jpg");

        InboundMessage message = InboundMessage.builder()
                .channel(CHANNEL)
                .senderId(SENDER_ID)
                .chatId(CHAT_ID)
                .content("Check this image")
                .attachments(attachments)
                .metadata(new HashMap<>())
                .build();

        assertThat(message.getAttachments()).isNotNull();
        assertThat(message.getAttachments()).hasSize(1);
    }

    @Test
    @DisplayName("Should handle metadata correctly")
    void testWithMetadata() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("isGroup", true);
        metadata.put("memberCount", 5);

        InboundMessage message = InboundMessage.builder()
                .channel(CHANNEL)
                .senderId(SENDER_ID)
                .chatId(CHAT_ID)
                .content("Group message")
                .attachments(new HashMap<>())
                .metadata(metadata)
                .build();

        assertThat(message.getMetadata()).isNotNull();
        assertThat(message.getMetadata()).containsEntry("isGroup", true);
    }

    @Test
    @DisplayName("Should handle thread_id field")
    void testWithThreadId() {
        InboundMessage message = InboundMessage.builder()
                .channel(CHANNEL)
                .senderId(SENDER_ID)
                .chatId(CHAT_ID)
                .content("Thread message")
                .threadId("thread123")
                .attachments(new HashMap<>())
                .metadata(new HashMap<>())
                .build();

        assertThat(message.getThreadId()).isEqualTo("thread123");
    }

    @Test
    @DisplayName("Should handle reply_to field")
    void testWithReplyTo() {
        InboundMessage message = InboundMessage.builder()
                .channel(CHANNEL)
                .senderId(SENDER_ID)
                .chatId(CHAT_ID)
                .content("Reply")
                .replyTo("original123")
                .attachments(new HashMap<>())
                .metadata(new HashMap<>())
                .build();

        assertThat(message.getReplyTo()).isEqualTo("original123");
    }

    @Test
    @DisplayName("Should handle no-args constructor")
    void testNoArgsConstructor() {
        InboundMessage message = new InboundMessage();

        assertThat(message).isNotNull();
        assertThat(message.getId()).isNull();
        assertThat(message.getChannel()).isNull();
        assertThat(message.getContent()).isNull();
    }

    @Test
    @DisplayName("Should handle all-args constructor")
    void testAllArgsConstructor() {
        Instant now = Instant.now();
        Map<String, Object> attachments = new HashMap<>();
        Map<String, Object> metadata = new HashMap<>();

        InboundMessage message = new InboundMessage(
                "msg1", CHANNEL, SENDER_ID, "TestUser", CHAT_ID,
                CONTENT, "text", attachments, metadata, now,
                "thread123", "original123"
        );

        assertThat(message.getId()).isEqualTo("msg1");
        assertThat(message.getChannel()).isEqualTo(CHANNEL);
        assertThat(message.getTimestamp()).isEqualTo(now);
        assertThat(message.getThreadId()).isEqualTo("thread123");
        assertThat(message.getReplyTo()).isEqualTo("original123");
    }

    @Test
    @DisplayName("Should handle different message types")
    void testDifferentMessageTypes() {
        InboundMessage textMsg = InboundMessage.create(CHANNEL, SENDER_ID, CHAT_ID, "text");
        InboundMessage commandMsg = InboundMessage.command(CHANNEL, SENDER_ID, CHAT_ID, "/start");
        InboundMessage customMsg = InboundMessage.builder()
                .channel(CHANNEL)
                .senderId(SENDER_ID)
                .chatId(CHAT_ID)
                .content("image")
                .type("image")
                .attachments(new HashMap<>())
                .metadata(new HashMap<>())
                .build();

        assertThat(textMsg.getType()).isEqualTo("text");
        assertThat(commandMsg.getType()).isEqualTo("command");
        assertThat(customMsg.getType()).isEqualTo("image");
    }

    @Test
    @DisplayName("Should generate unique IDs for each message")
    void testUniqueIds() {
        InboundMessage msg1 = InboundMessage.create(CHANNEL, SENDER_ID, CHAT_ID, "msg1");
        InboundMessage msg2 = InboundMessage.create(CHANNEL, SENDER_ID, CHAT_ID, "msg2");

        assertThat(msg1.getId()).isNotEqualTo(msg2.getId());
    }

    @Test
    @DisplayName("Should support setters for all fields")
    void testSetters() {
        InboundMessage message = new InboundMessage();

        message.setId("custom-id");
        message.setChannel("discord");
        message.setSenderId("user456");
        message.setSenderName("DiscordUser");
        message.setChatId("channel789");
        message.setContent("Updated content");
        message.setType("command");
        message.setThreadId("new-thread");
        message.setReplyTo("new-reply");

        assertThat(message.getId()).isEqualTo("custom-id");
        assertThat(message.getChannel()).isEqualTo("discord");
        assertThat(message.getSenderId()).isEqualTo("user456");
        assertThat(message.getSenderName()).isEqualTo("DiscordUser");
        assertThat(message.getChatId()).isEqualTo("channel789");
        assertThat(message.getContent()).isEqualTo("Updated content");
        assertThat(message.getType()).isEqualTo("command");
        assertThat(message.getThreadId()).isEqualTo("new-thread");
        assertThat(message.getReplyTo()).isEqualTo("new-reply");
    }

    @Test
    @DisplayName("Should handle empty content")
    void testEmptyContent() {
        InboundMessage message = InboundMessage.create(CHANNEL, SENDER_ID, CHAT_ID, "");

        assertThat(message.getContent()).isEmpty();
        assertThat(message.getType()).isEqualTo("text");
    }

    @Test
    @DisplayName("Should handle null fields gracefully")
    void testNullFields() {
        InboundMessage message = new InboundMessage();

        assertThat(message.getId()).isNull();
        assertThat(message.getChannel()).isNull();
        assertThat(message.getContent()).isNull();
        assertThat(message.getAttachments()).isNull();
        assertThat(message.getMetadata()).isNull();
        assertThat(message.getTimestamp()).isNull();
    }

    @Test
    @DisplayName("Should handle channel from different platforms")
    void testDifferentChannels() {
        String[] channels = {"telegram", "discord", "slack", "feishu", "whatsapp"};

        for (String channel : channels) {
            InboundMessage message = InboundMessage.create(channel, SENDER_ID, CHAT_ID, "test");
            assertThat(message.getChannel()).isEqualTo(channel);
        }
    }

    @Test
    @DisplayName("Should preserve instant timestamp")
    void testTimestampPreservation() {
        Instant now = Instant.now();
        InboundMessage message = InboundMessage.builder()
                .channel(CHANNEL)
                .senderId(SENDER_ID)
                .chatId(CHAT_ID)
                .content("test")
                .timestamp(now)
                .attachments(new HashMap<>())
                .metadata(new HashMap<>())
                .build();

        assertThat(message.getTimestamp()).isEqualTo(now);
    }

    @Test
    @DisplayName("Should handle attachments map modifications")
    void testAttachmentsModification() {
        InboundMessage message = InboundMessage.create(CHANNEL, SENDER_ID, CHAT_ID, "test");

        message.getAttachments().put("file", "data.txt");
        assertThat(message.getAttachments()).hasSize(1);

        message.getAttachments().put("image", "photo.jpg");
        assertThat(message.getAttachments()).hasSize(2);
    }

    @Test
    @DisplayName("Should handle metadata map modifications")
    void testMetadataModification() {
        InboundMessage message = InboundMessage.create(CHANNEL, SENDER_ID, CHAT_ID, "test");

        message.getMetadata().put("key1", "value1");
        assertThat(message.getMetadata()).containsEntry("key1", "value1");

        message.getMetadata().put("key2", 123);
        assertThat(message.getMetadata()).containsEntry("key2", 123);
    }
}
