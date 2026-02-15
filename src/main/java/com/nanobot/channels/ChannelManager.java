package com.nanobot.channels;

import com.nanobot.bus.InboundMessage;
import com.nanobot.bus.MessageBus;
import com.nanobot.bus.OutboundMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Manages all communication channels
 * Handles channel lifecycle, message routing, and statistics
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChannelManager {

    private final List<Channel> channels;
    private final MessageBus messageBus;

    private final Map<String, Channel> channelMap = new ConcurrentHashMap<>();
    private final Map<String, ChannelStats> statsMap = new ConcurrentHashMap<>();

    @PostConstruct
    public void initialize() {
        log.info("Initializing Channel Manager...");

        for (Channel channel : channels) {
            registerChannel(channel);
        }

        log.info("Channel Manager initialized with {} channels", channelMap.size());
    }

    /**
     * Register a channel
     */
    public void registerChannel(Channel channel) {
        String name = channel.getName();

        if (channelMap.containsKey(name)) {
            log.warn("Channel '{}' already registered, skipping duplicate", name);
            return;
        }

        channelMap.put(name, channel);
        statsMap.put(name, new ChannelStats(name));

        log.info("Registered channel: {} (display: {})", name, channel.getDisplayName());
    }

    /**
     * Unregister a channel
     */
    public Mono<Void> unregisterChannel(String name) {
        return Mono.fromCallable(() -> {
            Channel channel = channelMap.remove(name);
            if (channel != null) {
                channel.stop().subscribe();
                statsMap.remove(name);
                log.info("Unregistered channel: {}", name);
            }
        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic()).then();
    }

    /**
     * Start all channels
     */
    public Mono<Void> startAll() {
        log.info("Starting all channels...");

        return Flux.fromIterable(channels)
                .flatMap(channel -> {
                    log.info("Starting channel: {}", channel.getName());
                    return channel.start()
                            .doOnSuccess(v -> {
                                log.info("Channel {} started successfully", channel.getName());
                                subscribeToChannel(channel);
                            })
                            .onErrorResume(e -> {
                                log.error("Failed to start channel {}: {}", channel.getName(), e.getMessage());
                                return Mono.empty();
                            });
                })
                .then()
                .doOnSuccess(v -> log.info("All channels started"));
    }

    /**
     * Stop all channels
     */
    public Mono<Void> stopAll() {
        log.info("Stopping all channels...");

        return Flux.fromIterable(channels)
                .flatMap(channel -> {
                    log.info("Stopping channel: {}", channel.getName());
                    return channel.stop()
                            .doOnSuccess(v -> log.info("Channel {} stopped", channel.getName()))
                            .onErrorResume(e -> {
                                log.error("Error stopping channel {}: {}", channel.getName(), e.getMessage());
                                return Mono.empty();
                            });
                })
                .then()
                .doOnSuccess(v -> log.info("All channels stopped"));
    }

    /**
     * Start a specific channel
     */
    public Mono<Void> startChannel(String name) {
        Channel channel = channelMap.get(name);
        if (channel == null) {
            return Mono.error(new IllegalArgumentException("Channel not found: " + name));
        }

        log.info("Starting channel: {}", name);
        return channel.start()
                .doOnSuccess(v -> subscribeToChannel(channel))
                .doOnSuccess(v -> log.info("Channel {} started", name));
    }

    /**
     * Stop a specific channel
     */
    public Mono<Void> stopChannel(String name) {
        Channel channel = channelMap.get(name);
        if (channel == null) {
            return Mono.error(new IllegalArgumentException("Channel not found: " + name));
        }

        log.info("Stopping channel: {}", name);
        return channel.stop()
                .doOnSuccess(v -> log.info("Channel {} stopped", name));
    }

    /**
     * Send a message to a specific channel
     */
    public Mono<Void> send(OutboundMessage message) {
        String channelName = message.getChannel();
        Channel channel = channelMap.get(channelName);

        if (channel == null) {
            log.error("Channel not found: {}", channelName);
            return Mono.error(new IllegalArgumentException("Channel not found: " + channelName));
        }

        if (!channel.isRunning()) {
            log.warn("Channel {} is not running, message not sent", channelName);
            return Mono.empty();
        }

        return channel.send(message)
                .doOnSuccess(v -> incrementStat(channelName, "messagesSent"))
                .doOnError(e -> {
                    incrementStat(channelName, "errors");
                    log.error("Error sending message to channel {}: {}", channelName, e.getMessage());
                });
    }

    /**
     * Subscribe to channel's inbound messages
     */
    private void subscribeToChannel(Channel channel) {
        channel.getInboundStream()
                .doOnNext(msg -> {
                    log.trace("Received message from channel {}: {}",
                            channel.getName(), msg.getContent());
                    incrementStat(channel.getName(), "messagesReceived");
                    messageBus.publishInbound(msg).subscribe();
                })
                .doOnError(e -> {
                    incrementStat(channel.getName(), "errors");
                    log.error("Error in {} channel inbound stream: {}", channel.getName(), e.getMessage());
                })
                .subscribe();
    }

    /**
     * Get a channel by name
     */
    public Optional<Channel> getChannel(String name) {
        return Optional.ofNullable(channelMap.get(name));
    }

    /**
     * Get all channels
     */
    public List<Channel> getAllChannels() {
        return List.copyOf(channels);
    }

    /**
     * Get all running channels
     */
    public List<Channel> getRunningChannels() {
        return channels.stream()
                .filter(Channel::isRunning)
                .toList();
    }

    /**
     * Get channel statistics
     */
    public Map<String, Channel.ChannelStats> getAllStats() {
        Map<String, Channel.ChannelStats> stats = new HashMap<>();
        for (Channel channel : channels) {
            stats.put(channel.getName(), channel.getStats());
        }
        return stats;
    }

    /**
     * Get channel health status
     */
    public Map<String, Channel.HealthStatus> getHealthStatus() {
        Map<String, Channel.HealthStatus> health = new HashMap<>();
        for (Channel channel : channels) {
            health.put(channel.getName(), channel.getHealth());
        }
        return health;
    }

    /**
     * Get status summary
     */
    public String getStatusSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("Channel Status:\n");

        for (Channel channel : channels) {
            sb.append(String.format("  %s: %s (%s)\n",
                    channel.getName(),
                    channel.isRunning() ? "Running" : "Stopped",
                    channel.getHealth()
            ));
        }

        return sb.toString();
    }

    private void incrementStat(String channelName, String stat) {
        ChannelStats stats = statsMap.get(channelName);
        if (stats != null) {
            stats.increment(stat);
        }
    }

    @PreDestroy
    public void shutdown() {
        log.info("Shutting down Channel Manager...");
        stopAll().subscribe();
    }

    /**
     * Internal statistics for channels
     */
    private static class ChannelStats {
        private final String channelName;
        private final Map<String, Long> counters = new ConcurrentHashMap<>();

        ChannelStats(String channelName) {
            this.channelName = channelName;
        }

        void increment(String key) {
            counters.merge(key, 1L, Long::sum);
        }

        long get(String key) {
            return counters.getOrDefault(key, 0L);
        }
    }
}
