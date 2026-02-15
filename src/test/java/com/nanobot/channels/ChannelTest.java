package com.nanobot.channels;

import com.nanobot.bus.InboundMessage;
import com.nanobot.bus.OutboundMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for Channel interface
 */
@DisplayName("Channel Tests")
class ChannelTest {

    @Test
    @DisplayName("Should implement mock channel")
    void testMockChannel() {
        Channel mockChannel = new Channel() {
            private boolean running = false;

            @Override
            public String getName() {
                return "mock";
            }

            @Override
            public Mono<Void> start() {
                running = true;
                return Mono.empty();
            }

            @Override
            public Mono<Void> stop() {
                running = false;
                return Mono.empty();
            }

            @Override
            public boolean isRunning() {
                return running;
            }

            @Override
            public Mono<Void> send(OutboundMessage message) {
                return Mono.empty();
            }

            @Override
            public Flux<InboundMessage> getInboundStream() {
                return Flux.empty();
            }

            @Override
            public boolean isAllowed(String senderId) {
                return true;
            }

            @Override
            public boolean isAllowedChat(String chatId) {
                return true;
            }

            @Override
            public Set<String> getAllowedUsers() {
                return Set.of();
            }

            @Override
            public Set<String> getAllowedChats() {
                return Set.of();
            }

            @Override
            public ChannelStats getStats() {
                return new ChannelStats(getName(), isRunning(), 0, 0, 0);
            }

            @Override
            public java.util.Map<String, Object> getConfig() {
                return java.util.Map.of();
            }

            @Override
            public Mono<Void> updateConfig(java.util.Map<String, Object> config) {
                return Mono.empty();
            }

            @Override
            public HealthStatus getHealth() {
                return HealthStatus.HEALTHY;
            }
        };

        assertThat(mockChannel.getName()).isEqualTo("mock");
        assertThat(mockChannel.getDisplayName()).isEqualTo("Mock");
        assertThat(mockChannel.isAllowed("any")).isTrue();
        assertThat(mockChannel.isAllowedChat("any")).isTrue();
        assertThat(mockChannel.getAllowedUsers()).isEmpty();
        assertThat(mockChannel.getAllowedChats()).isEmpty();
    }

    @Test
    @DisplayName("Should handle channel stats")
    void testChannelStats() {
        Channel.ChannelStats stats = new Channel.ChannelStats(
                "telegram",
                true,
                100,
                50,
                2
        );

        assertThat(stats.name()).isEqualTo("telegram");
        assertThat(stats.running()).isTrue();
        assertThat(stats.messagesReceived()).isEqualTo(100);
        assertThat(stats.messagesSent()).isEqualTo(50);
        assertThat(stats.errors()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should handle health status enum")
    void testHealthStatusEnum() {
        Channel.HealthStatus[] statuses = Channel.HealthStatus.values();

        assertThat(statuses).containsExactlyInAnyOrder(
                Channel.HealthStatus.HEALTHY,
                Channel.HealthStatus.DEGRADED,
                Channel.HealthStatus.DISCONNECTED,
                Channel.HealthStatus.ERROR
        );
    }

    @Test
    @DisplayName("Should get display name correctly")
    void testGetDisplayName() {
        Channel telegramChannel = createChannel("telegram");
        Channel discordChannel = createChannel("discord");
        Channel slackChannel = createChannel("slack");

        assertThat(telegramChannel.getDisplayName()).isEqualTo("Telegram");
        assertThat(discordChannel.getDisplayName()).isEqualTo("Discord");
        assertThat(slackChannel.getDisplayName()).isEqualTo("Slack");
    }

    @Test
    @DisplayName("Should get display name with special channel names")
    void testGetDisplayNameSpecialNames() {
        Channel customChannel = createChannel("custom_channel");

        // Should capitalize first letter only
        assertThat(customChannel.getDisplayName()).isEqualTo("Custom_channel");
    }

    @Test
    @DisplayName("Should handle allowed users list")
    void testAllowedUsers() {
        Set<String> allowedUsers = Set.of("user1", "user2", "user3");

        Channel channel = new Channel() {
            @Override
            public String getName() {
                return "test";
            }

            @Override
            public Mono<Void> start() {
                return Mono.empty();
            }

            @Override
            public Mono<Void> stop() {
                return Mono.empty();
            }

            @Override
            public boolean isRunning() {
                return false;
            }

            @Override
            public Mono<Void> send(OutboundMessage message) {
                return Mono.empty();
            }

            @Override
            public Flux<InboundMessage> getInboundStream() {
                return Flux.empty();
            }

            @Override
            public boolean isAllowed(String senderId) {
                return allowedUsers.contains(senderId);
            }

            @Override
            public boolean isAllowedChat(String chatId) {
                return true;
            }

            @Override
            public Set<String> getAllowedUsers() {
                return allowedUsers;
            }

            @Override
            public Set<String> getAllowedChats() {
                return Set.of();
            }

            @Override
            public ChannelStats getStats() {
                return new ChannelStats(getName(), isRunning(), 0, 0, 0);
            }

            @Override
            public java.util.Map<String, Object> getConfig() {
                return java.util.Map.of();
            }

            @Override
            public Mono<Void> updateConfig(java.util.Map<String, Object> config) {
                return Mono.empty();
            }

            @Override
            public HealthStatus getHealth() {
                return HealthStatus.HEALTHY;
            }
        };

        assertThat(channel.isAllowed("user1")).isTrue();
        assertThat(channel.isAllowed("user2")).isTrue();
        assertThat(channel.isAllowed("user3")).isTrue();
        assertThat(channel.isAllowed("user4")).isFalse();
        assertThat(channel.getAllowedUsers()).containsExactlyInAnyOrder("user1", "user2", "user3");
    }

    @Test
    @DisplayName("Should handle empty allowed users list (allow all)")
    void testEmptyAllowedUsers() {
        Channel channel = new Channel() {
            @Override
            public String getName() {
                return "test";
            }

            @Override
            public Mono<Void> start() {
                return Mono.empty();
            }

            @Override
            public Mono<Void> stop() {
                return Mono.empty();
            }

            @Override
            public boolean isRunning() {
                return false;
            }

            @Override
            public Mono<Void> send(OutboundMessage message) {
                return Mono.empty();
            }

            @Override
            public Flux<InboundMessage> getInboundStream() {
                return Flux.empty();
            }

            @Override
            public boolean isAllowed(String senderId) {
                return getAllowedUsers().isEmpty() || getAllowedUsers().contains(senderId);
            }

            @Override
            public boolean isAllowedChat(String chatId) {
                return true;
            }

            @Override
            public Set<String> getAllowedUsers() {
                return Set.of();
            }

            @Override
            public Set<String> getAllowedChats() {
                return Set.of();
            }

            @Override
            public ChannelStats getStats() {
                return new ChannelStats(getName(), isRunning(), 0, 0, 0);
            }

            @Override
            public java.util.Map<String, Object> getConfig() {
                return java.util.Map.of();
            }

            @Override
            public Mono<Void> updateConfig(java.util.Map<String, Object> config) {
                return Mono.empty();
            }

            @Override
            public HealthStatus getHealth() {
                return HealthStatus.HEALTHY;
            }
        };

        assertThat(channel.isAllowed("any_user")).isTrue();
        assertThat(channel.getAllowedUsers()).isEmpty();
    }

    @Test
    @DisplayName("Should handle allowed chats list")
    void testAllowedChats() {
        Set<String> allowedChats = Set.of("chat1", "chat2");

        Channel channel = new Channel() {
            @Override
            public String getName() {
                return "test";
            }

            @Override
            public Mono<Void> start() {
                return Mono.empty();
            }

            @Override
            public Mono<Void> stop() {
                return Mono.empty();
            }

            @Override
            public boolean isRunning() {
                return false;
            }

            @Override
            public Mono<Void> send(OutboundMessage message) {
                return Mono.empty();
            }

            @Override
            public Flux<InboundMessage> getInboundStream() {
                return Flux.empty();
            }

            @Override
            public boolean isAllowed(String senderId) {
                return true;
            }

            @Override
            public boolean isAllowedChat(String chatId) {
                return allowedChats.contains(chatId);
            }

            @Override
            public Set<String> getAllowedUsers() {
                return Set.of();
            }

            @Override
            public Set<String> getAllowedChats() {
                return allowedChats;
            }

            @Override
            public ChannelStats getStats() {
                return new ChannelStats(getName(), isRunning(), 0, 0, 0);
            }

            @Override
            public java.util.Map<String, Object> getConfig() {
                return java.util.Map.of();
            }

            @Override
            public Mono<Void> updateConfig(java.util.Map<String, Object> config) {
                return Mono.empty();
            }

            @Override
            public HealthStatus getHealth() {
                return HealthStatus.HEALTHY;
            }
        };

        assertThat(channel.isAllowedChat("chat1")).isTrue();
        assertThat(channel.isAllowedChat("chat2")).isTrue();
        assertThat(channel.isAllowedChat("chat3")).isFalse();
    }

    @Test
    @DisplayName("Should handle health status")
    void testHealthStatus() {
        Channel healthyChannel = new Channel() {
            @Override
            public String getName() {
                return "healthy";
            }

            @Override
            public Mono<Void> start() {
                return Mono.empty();
            }

            @Override
            public Mono<Void> stop() {
                return Mono.empty();
            }

            @Override
            public boolean isRunning() {
                return true;
            }

            @Override
            public Mono<Void> send(OutboundMessage message) {
                return Mono.empty();
            }

            @Override
            public Flux<InboundMessage> getInboundStream() {
                return Flux.empty();
            }

            @Override
            public boolean isAllowed(String senderId) {
                return true;
            }

            @Override
            public boolean isAllowedChat(String chatId) {
                return true;
            }

            @Override
            public Set<String> getAllowedUsers() {
                return Set.of();
            }

            @Override
            public Set<String> getAllowedChats() {
                return Set.of();
            }

            @Override
            public ChannelStats getStats() {
                return new ChannelStats(getName(), isRunning(), 0, 0, 0);
            }

            @Override
            public java.util.Map<String, Object> getConfig() {
                return java.util.Map.of();
            }

            @Override
            public Mono<Void> updateConfig(java.util.Map<String, Object> config) {
                return Mono.empty();
            }

            @Override
            public HealthStatus getHealth() {
                return isRunning() ? HealthStatus.HEALTHY : HealthStatus.DISCONNECTED;
            }
        };

        assertThat(healthyChannel.getHealth()).isEqualTo(HealthStatus.HEALTHY);
    }

    @Test
    @DisplayName("Should handle degraded health status")
    void testDegradedHealthStatus() {
        Channel degradedChannel = new Channel() {
            private int errorCount = 15;

            @Override
            public String getName() {
                return "degraded";
            }

            @Override
            public Mono<Void> start() {
                return Mono.empty();
            }

            @Override
            public Mono<Void> stop() {
                return Mono.empty();
            }

            @Override
            public boolean isRunning() {
                return true;
            }

            @Override
            public Mono<Void> send(OutboundMessage message) {
                return Mono.empty();
            }

            @Override
            public Flux<InboundMessage> getInboundStream() {
                return Flux.empty();
            }

            @Override
            public boolean isAllowed(String senderId) {
                return true;
            }

            @Override
            public boolean isAllowedChat(String chatId) {
                return true;
            }

            @Override
            public Set<String> getAllowedUsers() {
                return Set.of();
            }

            @Override
            public Set<String> getAllowedChats() {
                return Set.of();
            }

            @Override
            public ChannelStats getStats() {
                return new ChannelStats(getName(), isRunning(), 0, 0, errorCount);
            }

            @Override
            public java.util.Map<String, Object> getConfig() {
                return java.util.Map.of();
            }

            @Override
            public Mono<Void> updateConfig(java.util.Map<String, Object> config) {
                return Mono.empty();
            }

            @Override
            public HealthStatus getHealth() {
                if (!isRunning()) {
                    return HealthStatus.DISCONNECTED;
                }
                return errorCount > 10 ? HealthStatus.DEGRADED : HealthStatus.HEALTHY;
            }
        };

        assertThat(degradedChannel.getHealth()).isEqualTo(HealthStatus.DEGRADED);
    }

    @Test
    @DisplayName("Should handle disconnected health status")
    void testDisconnectedHealthStatus() {
        Channel disconnectedChannel = new Channel() {
            @Override
            public String getName() {
                return "disconnected";
            }

            @Override
            public Mono<Void> start() {
                return Mono.empty();
            }

            @Override
            public Mono<Void> stop() {
                return Mono.empty();
            }

            @Override
            public boolean isRunning() {
                return false;
            }

            @Override
            public Mono<Void> send(OutboundMessage message) {
                return Mono.empty();
            }

            @Override
            public Flux<InboundMessage> getInboundStream() {
                return Flux.empty();
            }

            @Override
            public boolean isAllowed(String senderId) {
                return true;
            }

            @Override
            public boolean isAllowedChat(String chatId) {
                return true;
            }

            @Override
            public Set<String> getAllowedUsers() {
                return Set.of();
            }

            @Override
            public Set<String> getAllowedChats() {
                return Set.of();
            }

            @Override
            public ChannelStats getStats() {
                return new ChannelStats(getName(), isRunning(), 0, 0, 0);
            }

            @Override
            public java.util.Map<String, Object> getConfig() {
                return java.util.Map.of();
            }

            @Override
            public Mono<Void> updateConfig(java.util.Map<String, Object> config) {
                return Mono.empty();
            }

            @Override
            public HealthStatus getHealth() {
                return isRunning() ? HealthStatus.HEALTHY : HealthStatus.DISCONNECTED;
            }
        };

        assertThat(disconnectedChannel.getHealth()).isEqualTo(HealthStatus.DISCONNECTED);
    }

    private Channel createChannel(String name) {
        return new Channel() {
            @Override
            public String getName() {
                return name;
            }

            @Override
            public Mono<Void> start() {
                return Mono.empty();
            }

            @Override
            public Mono<Void> stop() {
                return Mono.empty();
            }

            @Override
            public boolean isRunning() {
                return false;
            }

            @Override
            public Mono<Void> send(OutboundMessage message) {
                return Mono.empty();
            }

            @Override
            public Flux<InboundMessage> getInboundStream() {
                return Flux.empty();
            }

            @Override
            public boolean isAllowed(String senderId) {
                return true;
            }

            @Override
            public boolean isAllowedChat(String chatId) {
                return true;
            }

            @Override
            public Set<String> getAllowedUsers() {
                return Set.of();
            }

            @Override
            public Set<String> getAllowedChats() {
                return Set.of();
            }

            @Override
            public ChannelStats getStats() {
                return new ChannelStats(getName(), isRunning(), 0, 0, 0);
            }

            @Override
            public java.util.Map<String, Object> getConfig() {
                return java.util.Map.of();
            }

            @Override
            public Mono<Void> updateConfig(java.util.Map<String, Object> config) {
                return Mono.empty();
            }

            @Override
            public HealthStatus getHealth() {
                return HealthStatus.HEALTHY;
            }
        };
    }
}
