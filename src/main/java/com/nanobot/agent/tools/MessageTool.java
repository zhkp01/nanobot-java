package com.nanobot.agent.tools;

import com.nanobot.bus.MessageBus;
import com.nanobot.bus.OutboundMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Message operations tool
 * Allows the agent to send messages to channels
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MessageTool implements Tool {

    private final MessageBus messageBus;

    private final Map<String, MessageQueue> queues = new ConcurrentHashMap<>();

    @Override
    public String getName() {
        return "message";
    }

    @Override
    public String getDescription() {
        return "Send messages to channels and manage message queues";
    }

    @Override
    public String getParameters() {
        return """
                {
                  "type": "object",
                  "properties": {
                    "action": {
                      "type": "string",
                      "enum": ["send", "queue", "broadcast"],
                      "description": "The message operation to perform"
                    },
                    "channel": {
                      "type": "string",
                      "description": "Target channel (telegram, discord, slack, etc.)"
                    },
                    "chat_id": {
                      "type": "string",
                      "description": "Target chat/room ID"
                    },
                    "content": {
                      "type": "string",
                      "description": "Message content"
                    },
                    "queue_name": {
                      "type": "string",
                      "description": "Queue name (for queue action)"
                    },
                    "delay": {
                      "type": "number",
                      "description": "Delay in seconds before sending (for queue action)"
                    }
                  },
                  "required": ["action"]
                }
                """;
    }

    @Override
    public List<String> validateParams(Map<String, Object> parameters) {
        List<String> errors = new ArrayList<>();

        String action = (String) parameters.get("action");

        if (action == null || action.isEmpty()) {
            errors.add("action is required");
        }

        String content = (String) parameters.get("content");
        if (content == null || content.isEmpty()) {
            errors.add("content is required");
        }

        return errors;
    }

    @Override
    public reactor.core.publisher.Mono<String> execute(Map<String, Object> parameters) {
        return reactor.core.publisher.Mono.fromCallable(() -> {
            String action = (String) parameters.get("action");

            return switch (action.toLowerCase()) {
                case "send" -> sendMessage(parameters);
                case "queue" -> queueMessage(parameters);
                case "broadcast" -> broadcastMessage(parameters);
                default -> "Error: Unknown action: " + action;
            };

        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .doOnError(e -> log.error("MessageTool error: {}", e.getMessage()));
    }

    @Override
    public String getCategory() {
        return "message";
    }

    /**
     * Send a message to a specific channel/chat
     */
    private String sendMessage(Map<String, Object> parameters) {
        String channel = (String) parameters.get("channel");
        String chatId = (String) parameters.get("chat_id");
        String content = (String) parameters.get("content");

        if (channel == null || channel.isEmpty()) {
            return "Error: channel is required for send action";
        }

        if (chatId == null || chatId.isEmpty()) {
            return "Error: chat_id is required for send action";
        }

        OutboundMessage message = OutboundMessage.text(channel, chatId, content);
        messageBus.publishOutbound(message).block();

        log.info("Sent message to channel {}: {}", channel, content);
        return "Message sent to " + channel + ":" + chatId;
    }

    /**
     * Queue a message for delayed sending
     */
    private String queueMessage(Map<String, Object> parameters) {
        String queueName = (String) parameters.get("queue_name");
        String content = (String) parameters.get("content");
        Integer delay = (Integer) parameters.get("delay");
        String channel = (String) parameters.get("channel");
        String chatId = (String) parameters.get("chat_id");

        if (queueName == null || queueName.isEmpty()) {
            queueName = "default";
        }

        if (delay == null || delay <= 0) {
            delay = 0;
        }

        MessageQueue queue = queues.computeIfAbsent(queueName, q -> new MessageQueue(q));

        QueuedMessage queued = QueuedMessage.builder()
                .content(content)
                .channel(channel)
                .chatId(chatId)
                .scheduledTime(Instant.now().plusSeconds(delay))
                .build();

        queue.addMessage(queued);

        log.info("Queued message '{}' in queue '{}' with delay {}s", content, queueName, delay);
        return String.format("Message queued in '%s' with %ds delay", queueName, delay);
    }

    /**
     * Broadcast a message to all active channels
     */
    private String broadcastMessage(Map<String, Object> parameters) {
        String content = (String) parameters.get("content");

        var stats = messageBus.getStats();

        int sent = 0;
        for (var entry : stats.channelMetrics().entrySet()) {
            String channel = entry.getKey();
            var metrics = entry.getValue();

            // Only broadcast to channels that have recent activity
            if (metrics.lastActivity > 0) {
                OutboundMessage message = OutboundMessage.command(channel, "broadcast", content);
                messageBus.publishOutbound(message).block();
                sent++;
            }
        }

        log.info("Broadcasted message to {} channels", sent);
        return "Message broadcasted to " + sent + " channels";
    }

    /**
     * Get a message queue
     */
    public MessageQueue getQueue(String name) {
        return queues.get(name);
    }

    /**
     * Process all queues (send due messages)
     */
    public reactor.core.publisher.Mono<Void> processQueues() {
        return reactor.core.publisher.Flux.fromIterable(queues.values())
                .flatMap(MessageQueue::process)
                .then();
    }

    /**
     * Message queue for delayed sending
     */
    public static class MessageQueue {
        private final String name;
        private final List<QueuedMessage> messages = new java.util.concurrent.CopyOnWriteArrayList<>();

        public MessageQueue(String name) {
            this.name = name;
        }

        public void addMessage(QueuedMessage message) {
            messages.add(message);
        }

        public reactor.core.publisher.Mono<Void> process() {
            return reactor.core.publisher.Mono.fromRunnable(() -> {
                List<QueuedMessage> toSend = new ArrayList<>();

                for (QueuedMessage msg : messages) {
                    if (msg.getScheduledTime().isBefore(java.time.Instant.now())) {
                        toSend.add(msg);
                    }
                }

                for (QueuedMessage msg : toSend) {
                    if (msg.getChannel() != null && msg.getChatId() != null) {
                        // Would send via MessageBus here
                        log.info("Sending queued message: {}", msg.getContent());
                    }
                    messages.remove(msg);
                }

            }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic()).then();
        }

        public int size() {
            return messages.size();
        }

        public List<QueuedMessage> getMessages() {
            return new ArrayList<>(messages);
        }

        public void clear() {
            messages.clear();
        }
    }

    /**
     * Queued message
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class QueuedMessage {
        private String content;
        private String channel;
        private String chatId;
        private Instant scheduledTime;
    }
}
