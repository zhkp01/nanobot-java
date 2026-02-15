package com.nanobot.session;

import com.nanobot.llm.ChatMessage;
import com.nanobot.llm.LLMProvider.ChatRole;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Represents a conversation session
 * Stores message history and metadata
 */
@Slf4j
@Data
public class Session {

    /**
     * Unique session identifier
     */
    private final String sessionId;

    /**
     * Channel name
     */
    private String channel;

    /**
     * User/Chat identifier
     */
    private String userId;

    /**
     * User name
     */
    private String userName;

    /**
     * Session creation time
     */
    private Instant createdAt;

    /**
     * Last activity time
     */
    private Instant lastActivity;

    /**
     * Message history
     */
    private final List<ChatMessage> history;

    /**
     * Maximum number of messages to keep in history
     */
    private int maxHistorySize;

    /**
     * Additional metadata
     */
    private java.util.Map<String, Object> metadata;

    public Session(String sessionId) {
        this.sessionId = sessionId;
        this.createdAt = Instant.now();
        this.lastActivity = Instant.now();
        this.history = new CopyOnWriteArrayList<>();
        this.maxHistorySize = 50;
        this.metadata = new java.util.concurrent.ConcurrentHashMap<>();
    }

    /**
     * Add a message to the history
     */
    public void addMessage(ChatMessage message) {
        history.add(message);
        lastActivity = Instant.now();

        // Trim history if needed
        while (history.size() > maxHistorySize) {
            history.remove(0);
        }

        log.trace("Added message to session {}: role={}, content length={}",
                sessionId, message.getRole(),
                message.getContent() != null ? message.getContent().length() : 0);
    }

    /**
     * Get recent messages from history
     */
    public List<ChatMessage> getRecentHistory(int count) {
        int start = Math.max(0, history.size() - count);
        return new ArrayList<>(history.subList(start, history.size()));
    }

    /**
     * Get all history
     */
    public List<ChatMessage> getHistory() {
        return new ArrayList<>(history);
    }

    /**
     * Get the last message
     */
    public ChatMessage getLastMessage() {
        return history.isEmpty() ? null : history.get(history.size() - 1);
    }

    /**
     * Clear the message history
     */
    public void clear() {
        history.clear();
        lastActivity = Instant.now();
        log.debug("Cleared history for session: {}", sessionId);
    }

    /**
     * Check if session has expired
     */
    public boolean isExpired(long timeoutMinutes) {
        return lastActivity.plusSeconds(timeoutMinutes * 60L).isBefore(Instant.now());
    }

    /**
     * Check if session is active (has recent messages)
     */
    public boolean isActive(long timeoutMinutes) {
        return !isExpired(timeoutMinutes);
    }

    /**
     * Get message count
     */
    public int getMessageCount() {
        return history.size();
    }

    /**
     * Get message count by role
     */
    public int getMessageCount(ChatRole role) {
        return (int) history.stream()
                .filter(msg -> msg.getRole() == role)
                .count();
    }

    /**
     * Get session duration
     */
    public long getDurationSeconds() {
        return java.time.Duration.between(createdAt, Instant.now()).getSeconds();
    }

    /**
     * Get metadata value
     */
    public Object getMetadata(String key) {
        return metadata.get(key);
    }

    /**
     * Set metadata value
     */
    public void setMetadata(String key, Object value) {
        metadata.put(key, value);
    }

    /**
     * Check if session is for a specific user
     */
    public boolean isForUser(String userId) {
        return this.userId != null && this.userId.equals(userId);
    }

    /**
     * Check if session is for a specific channel
     */
    public boolean isForChannel(String channel) {
        return this.channel != null && this.channel.equals(channel);
    }

    /**
     * Get session summary
     */
    public String getSummary() {
        return String.format(
                "Session[id=%s, channel=%s, user=%s, messages=%d, duration=%ds]",
                sessionId, channel, userName, history.size(), getDurationSeconds()
        );
    }

    /**
     * Export session to JSON
     */
    public String toJson() {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            return mapper.writeValueAsString(this);
        } catch (Exception e) {
            log.error("Failed to serialize session to JSON", e);
            return "{}";
        }
    }

    /**
     * Create a session from JSON
     */
    public static Session fromJson(String json) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            return mapper.readValue(json, Session.class);
        } catch (Exception e) {
            log.error("Failed to deserialize session from JSON", e);
            throw new RuntimeException("Invalid session JSON", e);
        }
    }
}
