package com.nanobot.channels.telegram;

import com.nanobot.bus.InboundMessage;
import com.nanobot.bus.OutboundMessage;
import com.nanobot.channels.Channel;
import com.nanobot.config.NanobotProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import reactor.core.scheduler.Schedulers;

import jakarta.annotation.PreDestroy;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Telegram channel implementation
 * Uses Telegram Bot API via long polling
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "nanobot.channels.telegram", name = "enabled", havingValue = "true")
public class TelegramChannel implements Channel, LongPollingSingleThreadUpdateConsumer {

    private final NanobotProperties properties;
    private final Sinks.Many<InboundMessage> inboundSink = Sinks.many().multicast().onBackpressureBuffer();

    private TelegramClient telegramClient;
    private TelegramBotsLongPollingApplication botsApplication;
    private volatile boolean running = false;
    private final Set<String> allowedUsers = ConcurrentHashMap.newKeySet();
    private final Set<String> allowedChats = ConcurrentHashMap.newKeySet();

    private long messagesReceived = 0;
    private long messagesSent = 0;
    private long errors = 0;

    @Override
    public String getName() {
        return "telegram";
    }

    @Override
    public String getDisplayName() {
        return "Telegram";
    }

    @Override
    public Mono<Void> start() {
        return Mono.fromCallable(() -> {
            String token = properties.getChannels().getTelegram().getToken();
            if (token == null || token.isEmpty()) {
                throw new IllegalStateException("Telegram token not configured");
            }

            // Initialize Telegram client
            telegramClient = new OkHttpTelegramClient(token);

            // Parse allowed users and chats
            parseAllowedUsers(properties.getChannels().getTelegram().getAllowedUsers());
            parseAllowedChats(properties.getChannels().getTelegram().getAllowedChats());

            // Start long polling
            botsApplication = new TelegramBotsLongPollingApplication();
            botsApplication.registerBot(token, this);

            running = true;
            log.info("Telegram channel started. Bot ID: {}", telegramClient.getBotToken().split(":")[0]);
            log.info("Allowed users: {}, Allowed chats: {}", allowedUsers, allowedChats);

        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Mono<Void> stop() {
        return Mono.fromCallable(() -> {
            running = false;

            if (botsApplication != null) {
                try {
                    botsApplication.stop();
                    log.info("Telegram channel stopped");
                } catch (Exception e) {
                    log.error("Error stopping Telegram channel", e);
                }
            }

        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public Mono<Void> send(OutboundMessage message) {
        return Mono.fromRunnable(() -> {
            try {
                String chatId = message.getChatId();
                String content = message.getContent();

                if (content == null || content.isEmpty()) {
                    log.warn("Empty message content, skipping");
                    return;
                }

                SendMessage sendMessage = SendMessage.builder()
                        .chatId(chatId)
                        .text(content)
                        .parseMode("Markdown")
                        .disableWebPagePreview(true)
                        .build();

                if (message.getReplyTo() != null) {
                    sendMessage.setReplyToMessageId(Integer.parseInt(message.getReplyTo()));
                }

                telegramClient.execute(sendMessage);
                messagesSent++;
                log.debug("Sent message to Telegram chat {}: {}", chatId, content);

            } catch (TelegramApiException e) {
                errors++;
                log.error("Error sending Telegram message: {}", e.getMessage());
            }
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Flux<InboundMessage> getInboundStream() {
        return inboundSink.asFlux();
    }

    @Override
    public boolean isAllowed(String senderId) {
        if (allowedUsers.isEmpty()) {
            return true; // Allow all if no restrictions
        }
        return allowedUsers.contains(senderId);
    }

    @Override
    public boolean isAllowedChat(String chatId) {
        if (allowedChats.isEmpty()) {
            return true; // Allow all if no restrictions
        }
        return allowedChats.contains(chatId);
    }

    @Override
    public Set<String> getAllowedUsers() {
        return Collections.unmodifiableSet(allowedUsers);
    }

    @Override
    public Set<String> getAllowedChats() {
        return Collections.unmodifiableSet(allowedChats);
    }

    @Override
    public ChannelStats getStats() {
        return new ChannelStats(getName(), running, messagesReceived, messagesSent, errors);
    }

    @Override
    public java.util.Map<String, Object> getConfig() {
        return java.util.Map.of(
                "enabled", true,
                "allowedUsers", allowedUsers,
                "allowedChats", allowedChats
        );
    }

    @Override
    public Mono<Void> updateConfig(java.util.Map<String, Object> config) {
        return Mono.fromRunnable(() -> {
            if (config.containsKey("allowedUsers")) {
                String users = config.get("allowedUsers").toString();
                parseAllowedUsers(users);
            }
            if (config.containsKey("allowedChats")) {
                String chats = config.get("allowedChats").toString();
                parseAllowedChats(chats);
            }
            log.info("Telegram channel config updated");
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public HealthStatus getHealth() {
        if (!running) {
            return HealthStatus.DISCONNECTED;
        }
        if (errors > 10) {
            return HealthStatus.DEGRADED;
        }
        return HealthStatus.HEALTHY;
    }

    /**
     * Process Telegram updates
     */
    @Override
    public void consume(Update update) {
        if (!update.hasMessage()) {
            return;
        }

        Message message = update.getMessage();
        String chatId = String.valueOf(message.getChatId());
        String userId = String.valueOf(message.getFrom().getId());
        String userName = message.getFrom().getUserName() != null
                ? message.getFrom().getUserName()
                : message.getFrom().getFirstName();

        // Check permissions
        if (!isAllowed(userId) && !isAllowedChat(chatId)) {
            log.debug("Unauthorized access from user {} in chat {}", userId, chatId);
            return;
        }

        String text = message.getText();
        if (text == null || text.isEmpty()) {
            return;
        }

        messagesReceived++;

        InboundMessage inbound = InboundMessage.builder()
                .id(String.valueOf(message.getMessageId()))
                .channel(getName())
                .senderId(userId)
                .senderName(userName)
                .chatId(chatId)
                .content(text)
                .type(text.startsWith("/") ? "command" : "text")
                .metadata(createMetadata(message))
                .timestamp(java.time.Instant.ofEpochSecond(message.getDate()))
                .build();

        inboundSink.tryEmitNext(inbound);
        log.trace("Received Telegram message from {}: {}", userName, text);
    }

    private java.util.Map<String, Object> createMetadata(Message message) {
        java.util.Map<String, Object> metadata = new java.util.HashMap<>();
        metadata.put("messageId", message.getMessageId());
        metadata.put("isGroupMessage", message.getChat().isGroupChat());
        metadata.put("isPrivateMessage", message.getChat().isUserChat());

        if (message.getReplyToMessage() != null) {
            metadata.put("replyTo", String.valueOf(message.getReplyToMessage().getMessageId()));
        }

        return metadata;
    }

    private void parseAllowedUsers(String usersStr) {
        allowedUsers.clear();
        if (usersStr != null && !usersStr.isEmpty()) {
            List.of(usersStr.split(","))
                    .stream()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .forEach(allowedUsers::add);
        }
    }

    private void parseAllowedChats(String chatsStr) {
        allowedChats.clear();
        if (chatsStr != null && !chatsStr.isEmpty()) {
            List.of(chatsStr.split(","))
                    .stream()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .forEach(allowedChats::add);
        }
    }

    @PreDestroy
    public void destroy() {
        stop().subscribe();
    }
}
