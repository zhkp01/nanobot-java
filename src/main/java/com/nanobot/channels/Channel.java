package com.nanobot.channels;

import com.nanobot.bus.InboundMessage;
import com.nanobot.bus.OutboundMessage;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Interface for communication channels
 * Channels represent external platforms like Telegram, Discord, Slack, etc.
 */
public interface Channel {

    /**
     * Get the unique name of this channel (telegram, discord, slack, etc.)
     */
    String getName();

    /**
     * Get the display name of this channel
     */
    default String getDisplayName() {
        return getName().substring(0, 1).toUpperCase() + getName().substring(1);
    }

    /**
     * Start the channel connection
     */
    Mono<Void> start();

    /**
     * Stop the channel connection
     */
    Mono<Void> stop();

    /**
     * Check if the channel is running
     */
    boolean isRunning();

    /**
     * Send an outbound message to the channel
     */
    Mono<Void> send(OutboundMessage message);

    /**
     * Get a stream of inbound messages from this channel
     */
    Flux<InboundMessage> getInboundStream();

    /**
     * Check if a sender is allowed to interact
     */
    boolean isAllowed(String senderId);

    /**
     * Check if a chat is allowed
     */
    boolean isAllowedChat(String chatId);

    /**
     * Get the set of allowed user IDs
     */
    Set<String> getAllowedUsers();

    /**
     * Get the set of allowed chat IDs
     */
    Set<String> getAllowedChats();

    /**
     * Get channel statistics
     */
    default ChannelStats getStats() {
        return new ChannelStats(getName(), isRunning(), 0, 0, 0);
    }

    /**
     * Get channel configuration
     */
    Map<String, Object> getConfig();

    /**
     * Update channel configuration
     */
    Mono<Void> updateConfig(Map<String, Object> config);

    /**
     * Get channel health status
     */
    default HealthStatus getHealth() {
        return isRunning() ? HealthStatus.HEALTHY : HealthStatus.DISCONNECTED;
    }

    /**
     * Channel statistics
     */
    record ChannelStats(
            String name,
            boolean running,
            long messagesReceived,
            long messagesSent,
            long errors
    ) {}

    /**
     * Health status
     */
    enum HealthStatus {
        HEALTHY,
        DEGRADED,
        DISCONNECTED,
        ERROR
    }
}
