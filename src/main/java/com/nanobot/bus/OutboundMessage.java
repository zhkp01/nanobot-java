package com.nanobot.bus;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Outbound message to external channels
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OutboundMessage {

    /**
     * Target channel
     */
    @JsonProperty("channel")
    private String channel;

    /**
     * Target chat/room ID
     */
    @JsonProperty("chat_id")
    private String chatId;

    /**
     * Target user ID (for DMs, null for channel messages)
     */
    @JsonProperty("user_id")
    private String userId;

    /**
     * Message content/text
     */
    @JsonProperty("content")
    private String content;

    /**
     * Message type (text, image, file, etc.)
     */
    @JsonProperty("type")
    private String type;

    /**
     * Optional attachments
     */
    @JsonProperty("attachments")
    private List<Attachment> attachments;

    /**
     * Optional message formatting options
     */
    @JsonProperty("formatting")
    private Formatting formatting;

    /**
     * Additional metadata for the channel
     */
    @JsonProperty("metadata")
    private Map<String, Object> metadata;

    /**
     * Original inbound message ID (for threading/replying)
     */
    @JsonProperty("reply_to")
    private String replyTo;

    /**
     * Thread ID for threaded conversations
     */
    @JsonProperty("thread_id")
    private String threadId;

    /**
     * Priority (low, normal, high)
     */
    @JsonProperty("priority")
    private String priority;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Attachment {
        /**
         * Attachment type (image, file, video, audio)
         */
        private String type;

        /**
         * File URL or data
         */
        private String url;

        /**
         * Filename
         */
        private String filename;

        /**
         * MIME type
         */
        private String mimeType;

        /**
         * File size in bytes
         */
        private Long size;

        /**
         * Thumbnail URL
         */
        private String thumbnail;

        /**
         * Additional metadata
         */
        private Map<String, Object> metadata;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Formatting {
        /**
         * Use Markdown formatting
         */
        private boolean markdown = true;

        /**
         * Use HTML formatting
         */
        private boolean html = false;

        /**
         * Parse mode (markdown, html, plain)
         */
        private String parseMode = "markdown";

        /**
         * Disable link preview
         */
        private boolean disablePreview = false;

        /**
         * Disable notification
         */
        private boolean silent = false;
    }

    public static OutboundMessage text(String channel, String chatId, String content) {
        return OutboundMessage.builder()
                .channel(channel)
                .chatId(chatId)
                .content(content)
                .type("text")
                .formatting(new Formatting())
                .metadata(new HashMap<>())
                .priority("normal")
                .build();
    }

    public static OutboundMessage reply(String channel, String chatId, String content, String replyTo) {
        return OutboundMessage.builder()
                .channel(channel)
                .chatId(chatId)
                .content(content)
                .type("text")
                .formatting(new Formatting())
                .replyTo(replyTo)
                .metadata(new HashMap<>())
                .priority("normal")
                .build();
    }

    public static OutboundMessage command(String channel, String chatId, String content) {
        return OutboundMessage.builder()
                .channel(channel)
                .chatId(chatId)
                .content(content)
                .type("command")
                .formatting(new Formatting())
                .metadata(new HashMap<>())
                .priority("high")
                .build();
    }
}
