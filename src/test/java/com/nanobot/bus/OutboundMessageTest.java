package com.nanobot.bus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for OutboundMessage
 */
@DisplayName("OutboundMessage Tests")
class OutboundMessageTest {

    private static final String CHANNEL = "telegram";
    private static final String CHAT_ID = "chat123";
    private static final String USER_ID = "user456";
    private static final String CONTENT = "Hello from Nanobot!";

    @Test
    @DisplayName("Should create outbound message using builder")
    void testCreateUsingBuilder() {
        OutboundMessage message = OutboundMessage.builder()
                .channel(CHANNEL)
                .chatId(CHAT_ID)
                .userId(USER_ID)
                .content(CONTENT)
                .type("text")
                .formatting(new OutboundMessage.Formatting())
                .metadata(new HashMap<>())
                .priority("normal")
                .build();

        assertThat(message).isNotNull();
        assertThat(message.getChannel()).isEqualTo(CHANNEL);
        assertThat(message.getChatId()).isEqualTo(CHAT_ID);
        assertThat(message.getUserId()).isEqualTo(USER_ID);
        assertThat(message.getContent()).isEqualTo(CONTENT);
        assertThat(message.getType()).isEqualTo("text");
        assertThat(message.getPriority()).isEqualTo("normal");
    }

    @Test
    @DisplayName("Should create text message using factory method")
    void testCreateTextMessage() {
        OutboundMessage message = OutboundMessage.text(CHANNEL, CHAT_ID, CONTENT);

        assertThat(message).isNotNull();
        assertThat(message.getChannel()).isEqualTo(CHANNEL);
        assertThat(message.getChatId()).isEqualTo(CHAT_ID);
        assertThat(message.getContent()).isEqualTo(CONTENT);
        assertThat(message.getType()).isEqualTo("text");
        assertThat(message.getPriority()).isEqualTo("normal");
        assertThat(message.getFormatting()).isNotNull();
        assertThat(message.getFormatting().isMarkdown()).isTrue();
    }

    @Test
    @DisplayName("Should create reply message using factory method")
    void testCreateReplyMessage() {
        String replyToId = "msg789";
        OutboundMessage message = OutboundMessage.reply(CHANNEL, CHAT_ID, CONTENT, replyToId);

        assertThat(message).isNotNull();
        assertThat(message.getChannel()).isEqualTo(CHANNEL);
        assertThat(message.getChatId()).isEqualTo(CHAT_ID);
        assertThat(message.getContent()).isEqualTo(CONTENT);
        assertThat(message.getReplyTo()).isEqualTo(replyToId);
    }

    @Test
    @DisplayName("Should create command message using factory method")
    void testCreateCommandMessage() {
        OutboundMessage message = OutboundMessage.command(CHANNEL, CHAT_ID, "/status");

        assertThat(message).isNotNull();
        assertThat(message.getContent()).isEqualTo("/status");
        assertThat(message.getType()).isEqualTo("command");
        assertThat(message.getPriority()).isEqualTo("high");
    }

    @Test
    @DisplayName("Should handle formatting correctly")
    void testFormatting() {
        OutboundMessage.Formatting formatting = OutboundMessage.Formatting.builder()
                .markdown(true)
                .html(false)
                .parseMode("markdown")
                .disablePreview(true)
                .silent(true)
                .build();

        OutboundMessage message = OutboundMessage.builder()
                .channel(CHANNEL)
                .chatId(CHAT_ID)
                .content(CONTENT)
                .formatting(formatting)
                .metadata(new HashMap<>())
                .build();

        assertThat(message.getFormatting()).isNotNull();
        assertThat(message.getFormatting().isMarkdown()).isTrue();
        assertThat(message.getFormatting().isHtml()).isFalse();
        assertThat(message.getFormatting().isDisablePreview()).isTrue();
        assertThat(message.getFormatting().isSilent()).isTrue();
        assertThat(message.getFormatting().getParseMode()).isEqualTo("markdown");
    }

    @Test
    @DisplayName("Should handle attachments correctly")
    void testWithAttachments() {
        List<OutboundMessage.Attachment> attachments = new ArrayList<>();
        attachments.add(OutboundMessage.Attachment.builder()
                .type("image")
                .url("https://example.com/image.jpg")
                .filename("image.jpg")
                .mimeType("image/jpeg")
                .size(102400L)
                .build());

        OutboundMessage message = OutboundMessage.builder()
                .channel(CHANNEL)
                .chatId(CHAT_ID)
                .content("Check this image")
                .attachments(attachments)
                .metadata(new HashMap<>())
                .build();

        assertThat(message.getAttachments()).isNotNull();
        assertThat(message.getAttachments()).hasSize(1);
        assertThat(message.getAttachments().get(0).getType()).isEqualTo("image");
    }

    @Test
    @DisplayName("Should handle multiple attachments")
    void testMultipleAttachments() {
        List<OutboundMessage.Attachment> attachments = new ArrayList<>();
        attachments.add(OutboundMessage.Attachment.builder()
                .type("image")
                .url("image1.jpg")
                .build());
        attachments.add(OutboundMessage.Attachment.builder()
                .type("file")
                .url("document.pdf")
                .build());
        attachments.add(OutboundMessage.Attachment.builder()
                .type("video")
                .url("video.mp4")
                .build());

        OutboundMessage message = OutboundMessage.builder()
                .channel(CHANNEL)
                .chatId(CHAT_ID)
                .content("Multiple attachments")
                .attachments(attachments)
                .metadata(new HashMap<>())
                .build();

        assertThat(message.getAttachments()).hasSize(3);
    }

    @Test
    @DisplayName("Should handle attachment with thumbnail")
    void testAttachmentWithThumbnail() {
        OutboundMessage.Attachment attachment = OutboundMessage.Attachment.builder()
                .type("image")
                .url("https://example.com/image.jpg")
                .thumbnail("https://example.com/thumb.jpg")
                .build();

        assertThat(attachment.getThumbnail()).isEqualTo("https://example.com/thumb.jpg");
    }

    @Test
    @DisplayName("Should handle attachment with metadata")
    void testAttachmentWithMetadata() {
        Map<String, Object> attachmentMeta = new HashMap<>();
        attachmentMeta.put("width", 1920);
        attachmentMeta.put("height", 1080);

        OutboundMessage.Attachment attachment = OutboundMessage.Attachment.builder()
                .type("image")
                .url("image.jpg")
                .metadata(attachmentMeta)
                .build();

        assertThat(attachment.getMetadata()).isNotNull();
        assertThat(attachment.getMetadata()).containsEntry("width", 1920);
    }

    @Test
    @DisplayName("Should handle different priorities")
    void testDifferentPriorities() {
        OutboundMessage lowPriority = OutboundMessage.builder()
                .channel(CHANNEL)
                .chatId(CHAT_ID)
                .content("Low priority")
                .priority("low")
                .metadata(new HashMap<>())
                .build();

        OutboundMessage normalPriority = OutboundMessage.text(CHANNEL, CHAT_ID, "Normal priority");

        OutboundMessage highPriority = OutboundMessage.command(CHANNEL, CHAT_ID, "/help");

        assertThat(lowPriority.getPriority()).isEqualTo("low");
        assertThat(normalPriority.getPriority()).isEqualTo("normal");
        assertThat(highPriority.getPriority()).isEqualTo("high");
    }

    @Test
    @DisplayName("Should handle thread_id field")
    void testWithThreadId() {
        OutboundMessage message = OutboundMessage.builder()
                .channel(CHANNEL)
                .chatId(CHAT_ID)
                .content("Thread message")
                .threadId("thread123")
                .metadata(new HashMap<>())
                .build();

        assertThat(message.getThreadId()).isEqualTo("thread123");
    }

    @Test
    @DisplayName("Should handle reply_to field")
    void testWithReplyTo() {
        OutboundMessage message = OutboundMessage.builder()
                .channel(CHANNEL)
                .chatId(CHAT_ID)
                .content("Reply")
                .replyTo("original123")
                .metadata(new HashMap<>())
                .build();

        assertThat(message.getReplyTo()).isEqualTo("original123");
    }

    @Test
    @DisplayName("Should handle no-args constructor")
    void testNoArgsConstructor() {
        OutboundMessage message = new OutboundMessage();

        assertThat(message).isNotNull();
        assertThat(message.getChannel()).isNull();
        assertThat(message.getContent()).isNull();
        assertThat(message.getFormatting()).isNull();
    }

    @Test
    @DisplayName("Should handle all-args constructor")
    void testAllArgsConstructor() {
        List<OutboundMessage.Attachment> attachments = new ArrayList<>();
        OutboundMessage.Formatting formatting = new OutboundMessage.Formatting();
        Map<String, Object> metadata = new HashMap<>();

        OutboundMessage message = new OutboundMessage(
                CHANNEL, CHAT_ID, USER_ID, CONTENT, "text",
                attachments, formatting, metadata, "reply123", "thread456", "high"
        );

        assertThat(message.getChannel()).isEqualTo(CHANNEL);
        assertThat(message.getChatId()).isEqualTo(CHAT_ID);
        assertThat(message.getUserId()).isEqualTo(USER_ID);
        assertThat(message.getReplyTo()).isEqualTo("reply123");
        assertThat(message.getThreadId()).isEqualTo("thread456");
        assertThat(message.getPriority()).isEqualTo("high");
    }

    @Test
    @DisplayName("Should handle different message types")
    void testDifferentMessageTypes() {
        OutboundMessage textMsg = OutboundMessage.builder()
                .channel(CHANNEL)
                .chatId(CHAT_ID)
                .content("text")
                .type("text")
                .metadata(new HashMap<>())
                .build();

        OutboundMessage imageMsg = OutboundMessage.builder()
                .channel(CHANNEL)
                .chatId(CHAT_ID)
                .content("image")
                .type("image")
                .metadata(new HashMap<>())
                .build();

        OutboundMessage fileMsg = OutboundMessage.builder()
                .channel(CHANNEL)
                .chatId(CHAT_ID)
                .content("file")
                .type("file")
                .metadata(new HashMap<>())
                .build();

        assertThat(textMsg.getType()).isEqualTo("text");
        assertThat(imageMsg.getType()).isEqualTo("image");
        assertThat(fileMsg.getType()).isEqualTo("file");
    }

    @Test
    @DisplayName("Should handle metadata correctly")
    void testMetadata() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("isBroadcast", true);
        metadata.put("replyCount", 5);

        OutboundMessage message = OutboundMessage.builder()
                .channel(CHANNEL)
                .chatId(CHAT_ID)
                .content("Message with metadata")
                .metadata(metadata)
                .build();

        assertThat(message.getMetadata()).isNotNull();
        assertThat(message.getMetadata()).containsEntry("isBroadcast", true);
        assertThat(message.getMetadata()).containsEntry("replyCount", 5);
    }

    @Test
    @DisplayName("Should support setters for all fields")
    void testSetters() {
        OutboundMessage message = new OutboundMessage();

        message.setChannel("discord");
        message.setChatId("channel789");
        message.setUserId("user456");
        message.setContent("Updated content");
        message.setType("command");
        message.setThreadId("new-thread");
        message.setReplyTo("new-reply");
        message.setPriority("low");

        assertThat(message.getChannel()).isEqualTo("discord");
        assertThat(message.getChatId()).isEqualTo("channel789");
        assertThat(message.getUserId()).isEqualTo("user456");
        assertThat(message.getContent()).isEqualTo("Updated content");
        assertThat(message.getType()).isEqualTo("command");
        assertThat(message.getThreadId()).isEqualTo("new-thread");
        assertThat(message.getReplyTo()).isEqualTo("new-reply");
        assertThat(message.getPriority()).isEqualTo("low");
    }

    @Test
    @DisplayName("Should handle empty content")
    void testEmptyContent() {
        OutboundMessage message = OutboundMessage.text(CHANNEL, CHAT_ID, "");

        assertThat(message.getContent()).isEmpty();
        assertThat(message.getType()).isEqualTo("text");
    }

    @Test
    @DisplayName("Should handle null fields gracefully")
    void testNullFields() {
        OutboundMessage message = new OutboundMessage();

        assertThat(message.getChannel()).isNull();
        assertThat(message.getContent()).isNull();
        assertThat(message.getUserId()).isNull();
        assertThat(message.getAttachments()).isNull();
        assertThat(message.getFormatting()).isNull();
        assertThat(message.getMetadata()).isNull();
    }

    @Test
    @DisplayName("Should handle channel from different platforms")
    void testDifferentChannels() {
        String[] channels = {"telegram", "discord", "slack", "feishu", "whatsapp"};

        for (String channel : channels) {
            OutboundMessage message = OutboundMessage.text(channel, CHAT_ID, "test");
            assertThat(message.getChannel()).isEqualTo(channel);
        }
    }

    @Test
    @DisplayName("Should handle formatting setters")
    void testFormattingSetters() {
        OutboundMessage.Formatting formatting = new OutboundMessage.Formatting();

        formatting.setMarkdown(false);
        formatting.setHtml(true);
        formatting.setParseMode("html");
        formatting.setDisablePreview(true);
        formatting.setSilent(false);

        assertThat(formatting.isMarkdown()).isFalse();
        assertThat(formatting.isHtml()).isTrue();
        assertThat(formatting.getParseMode()).isEqualTo("html");
        assertThat(formatting.isDisablePreview()).isTrue();
        assertThat(formatting.isSilent()).isFalse();
    }

    @Test
    @DisplayName("Should handle attachment enum values")
    void testAttachmentTypes() {
        String[] types = {"image", "file", "video", "audio", "document"};

        for (String type : types) {
            OutboundMessage.Attachment attachment = OutboundMessage.Attachment.builder()
                    .type(type)
                    .url("example." + type)
                    .build();

            assertThat(attachment.getType()).isEqualTo(type);
        }
    }

    @Test
    @DisplayName("Should handle attachment null fields")
    void testAttachmentNullFields() {
        OutboundMessage.Attachment attachment = new OutboundMessage.Attachment();

        assertThat(attachment.getType()).isNull();
        assertThat(attachment.getUrl()).isNull();
        assertThat(attachment.getFilename()).isNull();
        assertThat(attachment.getMimeType()).isNull();
        assertThat(attachment.getSize()).isNull();
    }

    @Test
    @DisplayName("Should handle all-args attachment constructor")
    void testAttachmentAllArgsConstructor() {
        Map<String, Object> meta = new HashMap<>();
        meta.put("key", "value");

        OutboundMessage.Attachment attachment = new OutboundMessage.Attachment(
                "image", "https://example.com/image.jpg", "image.jpg",
                "image/jpeg", 102400L, "https://example.com/thumb.jpg", meta
        );

        assertThat(attachment.getType()).isEqualTo("image");
        assertThat(attachment.getUrl()).isEqualTo("https://example.com/image.jpg");
        assertThat(attachment.getFilename()).isEqualTo("image.jpg");
        assertThat(attachment.getMimeType()).isEqualTo("image/jpeg");
        assertThat(attachment.getSize()).isEqualTo(102400L);
        assertThat(attachment.getThumbnail()).isEqualTo("https://example.com/thumb.jpg");
        assertThat(attachment.getMetadata()).isEqualTo(meta);
    }
}
