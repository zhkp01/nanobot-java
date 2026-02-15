package com.nanobot.bus;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Inbound message from external channels
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InboundMessage {

    /**
     * Unique message ID
     */
    @JsonProperty("id")
    private String id;

    /**
     * Channel source (telegram, discord, slack, etc.)
     */
    @JsonProperty("channel")
    private String channel;

    /**
     * Sender ID (user ID or chat ID)
     */
    @JsonProperty("sender_id")
    private String senderId;

    /**
     * Sender display name
     */
    @JsonProperty("sender_name")
    private String senderName;

    /**
     * Chat/Room ID (may be same as sender_id for private messages)
     */
    @JsonProperty("chat_id")
    private String chatId;

    /**
     * Message content/text
     */
    @JsonProperty("content")
    private String content;

    /**
     * Message type (text, command, image, etc.)
     */
    @JsonProperty("type")
    private String type;

    /**
     * Optional attachments (file URLs, image URLs)
     */
    @JsonProperty("attachments")
    private Map<String, Object> attachments;

    /**
     * Additional metadata
     */
    @JsonProperty("metadata")
    private Map<String, Object> metadata;

    /**
     * Timestamp when message was received
     */
    @JsonProperty("timestamp")
    private Instant timestamp;

    /**
     * Thread/Conversation ID for threaded conversations
     */
    @JsonProperty("thread_id")
    private String threadId;

    /**
     * Reply to message ID (if this is a reply)
     */
    @JsonProperty("reply_to")
    private String replyTo;

    public static InboundMessage create(String channel, String senderId, String chatId, String content) {
        return InboundMessage.builder()
                .id(java.util.UUID.randomUUID().toString())
                .channel(channel)
                .senderId(senderId)
                .chatId(chatId)
                .content(content)
                .type("text")
                .attachments(new HashMap<>())
                .metadata(new HashMap<>())
                .timestamp(Instant.now())
                .build();
    }

    public static InboundMessage command(String channel, String senderId, String chatId, String command) {
        return InboundMessage.builder()
                .id(java.util.UUID.randomUUID().toString())
                .channel(channel)
                .senderId(senderId)
                .chatId(chatId)
                .content(command)
                .type("command")
                .attachments(new HashMap<>())
                .metadata(new HashMap<>())
                .timestamp(Instant.now())
                .build();
    }
}
