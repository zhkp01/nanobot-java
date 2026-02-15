package com.nanobot.bus;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Reactive message bus using Project Reactor Sinks
 * Handles both inbound (from channels) and outbound (to channels) messages
 */
@Slf4j
@Service
public class MessageBus {

    private final Sinks.Many<InboundMessage> inboundSink;
    private final Sinks.Many<OutboundMessage> outboundSink;

    private final AtomicLong inboundCount = new AtomicLong(0);
    private final AtomicLong outboundCount = new AtomicLong(0);
    private final AtomicLong errorCount = new AtomicLong(0);

    private final ConcurrentHashMap<String, MessageMetrics> channelMetrics = new ConcurrentHashMap<>();

    public MessageBus() {
        // Create multicast sinks with backpressure buffer
        this.inboundSink = Sinks.many()
                .multicast()
                .onBackpressureBuffer(1000, () -> {
                    log.warn("Inbound message buffer full, dropping oldest message");
                });

        this.outboundSink = Sinks.many()
                .multicast()
                .onBackpressureBuffer(1000, () -> {
                    log.warn("Outbound message buffer full, dropping oldest message");
                });

        log.info("MessageBus initialized with reactive sinks");
    }

    /**
     * Publish an inbound message from a channel
     */
    public Mono<Void> publishInbound(InboundMessage message) {
        return Mono.fromRunnable(() -> {
            Sinks.EmitResult result = inboundSink.tryEmitNext(message);
            handleEmitResult(result, "inbound", message.getId());
            updateMetrics("inbound", message.getChannel());
            inboundCount.incrementAndGet();
            log.debug("Published inbound message: {} from channel: {}", message.getId(), message.getChannel());
        }).onErrorResume(e -> {
            errorCount.incrementAndGet();
            log.error("Failed to publish inbound message: {}", message.getId(), e);
            return Mono.empty();
        });
    }

    /**
     * Publish an outbound message to a channel
     */
    public Mono<Void> publishOutbound(OutboundMessage message) {
        return Mono.fromRunnable(() -> {
            Sinks.EmitResult result = outboundSink.tryEmitNext(message);
            handleEmitResult(result, "outbound", message.getChatId());
            updateMetrics("outbound", message.getChannel());
            outboundCount.incrementAndGet();
            log.debug("Published outbound message to channel: {}", message.getChannel());
        }).onErrorResume(e -> {
            errorCount.incrementAndGet();
            log.error("Failed to publish outbound message to channel: {}", message.getChannel(), e);
            return Mono.empty();
        });
    }

    /**
     * Get a Flux of inbound messages
     */
    public Flux<InboundMessage> inboundMessages() {
        return inboundSink.asFlux()
                .doOnNext(msg -> log.trace("Processing inbound message: {}", msg.getId()))
                .doOnError(e -> {
                    errorCount.incrementAndGet();
                    log.error("Error in inbound message stream", e);
                });
    }

    /**
     * Get a Flux of outbound messages
     */
    public Flux<OutboundMessage> outboundMessages() {
        return outboundSink.asFlux()
                .doOnNext(msg -> log.trace("Processing outbound message to channel: {}", msg.getChannel()))
                .doOnError(e -> {
                    errorCount.incrementAndGet();
                    log.error("Error in outbound message stream", e);
                });
    }

    /**
     * Get inbound messages filtered by channel
     */
    public Flux<InboundMessage> inboundMessagesByChannel(String channel) {
        return inboundMessages()
                .filter(msg -> channel.equals(msg.getChannel()));
    }

    /**
     * Get inbound messages filtered by sender
     */
    public Flux<InboundMessage> inboundMessagesBySender(String senderId) {
        return inboundMessages()
                .filter(msg -> senderId.equals(msg.getSenderId()));
    }

    /**
     * Get outbound messages filtered by channel
     */
    public Flux<OutboundMessage> outboundMessagesByChannel(String channel) {
        return outboundMessages()
                .filter(msg -> channel.equals(msg.getChannel()));
    }

    /**
     * Wait for a specific inbound message
     */
    public Mono<InboundMessage> waitForInbound(String messageId, Duration timeout) {
        return inboundMessages()
                .filter(msg -> messageId.equals(msg.getId()))
                .next()
                .timeout(timeout);
    }

    /**
     * Wait for a specific outbound message
     */
    public Mono<OutboundMessage> waitForOutbound(String chatId, Duration timeout) {
        return outboundMessages()
                .filter(msg -> chatId.equals(msg.getChatId()))
                .next()
                .timeout(timeout);
    }

    /**
     * Get message statistics
     */
    public MessageStats getStats() {
        return new MessageStats(
                inboundCount.get(),
                outboundCount.get(),
                errorCount.get(),
                new ConcurrentHashMap<>(channelMetrics)
        );
    }

    /**
     * Reset statistics
     */
    public void resetStats() {
        inboundCount.set(0);
        outboundCount.set(0);
        errorCount.set(0);
        channelMetrics.clear();
    }

    private void handleEmitResult(Sinks.EmitResult result, String type, String id) {
        if (result.isFailure()) {
            errorCount.incrementAndGet();
            log.warn("Failed to emit {} message {}: {}", type, id, result);
        }
    }

    private void updateMetrics(String direction, String channel) {
        channelMetrics.compute(channel, (k, metrics) -> {
            if (metrics == null) {
                metrics = new MessageMetrics();
            }
            if ("inbound".equals(direction)) {
                metrics.inboundCount.incrementAndGet();
            } else {
                metrics.outboundCount.incrementAndGet();
            }
            metrics.lastActivity = System.currentTimeMillis();
            return metrics;
        });
    }

    @PreDestroy
    public void shutdown() {
        log.info("Shutting down MessageBus. Stats: inbound={}, outbound={}, errors={}",
                inboundCount.get(), outboundCount.get(), errorCount.get());

        inboundSink.tryEmitComplete();
        outboundSink.tryEmitComplete();
    }

    /**
     * Message statistics
     */
    public record MessageStats(
            long inboundCount,
            long outboundCount,
            long errorCount,
            ConcurrentHashMap<String, MessageMetrics> channelMetrics
    ) {}

    /**
     * Per-channel metrics
     */
    public static class MessageMetrics {
        public final AtomicLong inboundCount = new AtomicLong(0);
        public final AtomicLong outboundCount = new AtomicLong(0);
        public volatile long lastActivity = 0;

        public long getInboundCount() {
            return inboundCount.get();
        }

        public long getOutboundCount() {
            return outboundCount.get();
        }

        public long getLastActivity() {
            return lastActivity;
        }
    }
}
