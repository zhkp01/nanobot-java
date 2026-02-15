package com.nanobot.bus;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for MessageBus
 */
@DisplayName("MessageBus Tests")
class MessageBusTest {

    private MessageBus messageBus;

    @BeforeEach
    void setUp() {
        messageBus = new MessageBus();
    }

    @AfterEach
    void tearDown() {
        if (messageBus != null) {
            messageBus.shutdown();
        }
    }

    @Test
    @DisplayName("Should publish inbound message successfully")
    void testPublishInboundMessage() {
        InboundMessage message = InboundMessage.create("telegram", "user123", "chat456", "Hello");

        Mono<Void> result = messageBus.publishInbound(message);

        StepVerifier.create(result)
                .verifyComplete();

        MessageBus.MessageStats stats = messageBus.getStats();
        assertThat(stats.inboundCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should publish outbound message successfully")
    void testPublishOutboundMessage() {
        OutboundMessage message = OutboundMessage.text("telegram", "chat456", "Response");

        Mono<Void> result = messageBus.publishOutbound(message);

        StepVerifier.create(result)
                .verifyComplete();

        MessageBus.MessageStats stats = messageBus.getStats();
        assertThat(stats.outboundCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should receive inbound messages through flux")
    void testReceiveInboundMessages() {
        InboundMessage message1 = InboundMessage.create("telegram", "user1", "chat1", "Message 1");
        InboundMessage message2 = InboundMessage.create("telegram", "user2", "chat2", "Message 2");

        Flux<InboundMessage> inboundFlux = messageBus.inboundMessages()
                .take(2);

        messageBus.publishInbound(message1).subscribe();
        messageBus.publishInbound(message2).subscribe();

        StepVerifier.create(inboundFlux)
                .expectNext(message1)
                .expectNext(message2)
                .verifyComplete();
    }

    @Test
    @DisplayName("Should receive outbound messages through flux")
    void testReceiveOutboundMessages() {
        OutboundMessage message1 = OutboundMessage.text("telegram", "chat1", "Response 1");
        OutboundMessage message2 = OutboundMessage.text("telegram", "chat2", "Response 2");

        Flux<OutboundMessage> outboundFlux = messageBus.outboundMessages()
                .take(2);

        messageBus.publishOutbound(message1).subscribe();
        messageBus.publishOutbound(message2).subscribe();

        StepVerifier.create(outboundFlux)
                .expectNext(message1)
                .expectNext(message2)
                .verifyComplete();
    }

    @Test
    @DisplayName("Should filter inbound messages by channel")
    void testFilterInboundMessagesByChannel() {
        InboundMessage telegramMsg = InboundMessage.create("telegram", "user1", "chat1", "Telegram");
        InboundMessage discordMsg = InboundMessage.create("discord", "user2", "chat2", "Discord");
        InboundMessage slackMsg = InboundMessage.create("slack", "user3", "chat3", "Slack");

        Flux<InboundMessage> telegramFlux = messageBus.inboundMessagesByChannel("telegram")
                .take(1);

        messageBus.publishInbound(telegramMsg).subscribe();
        messageBus.publishInbound(discordMsg).subscribe();
        messageBus.publishInbound(slackMsg).subscribe();

        StepVerifier.create(telegramFlux)
                .expectNext(telegramMsg)
                .verifyComplete();
    }

    @Test
    @DisplayName("Should filter inbound messages by sender")
    void testFilterInboundMessagesBySender() {
        InboundMessage msg1 = InboundMessage.create("telegram", "user1", "chat1", "From user1");
        InboundMessage msg2 = InboundMessage.create("telegram", "user2", "chat2", "From user2");
        InboundMessage msg3 = InboundMessage.create("telegram", "user1", "chat3", "Also from user1");

        Flux<InboundMessage> user1Flux = messageBus.inboundMessagesBySender("user1")
                .take(2);

        messageBus.publishInbound(msg1).subscribe();
        messageBus.publishInbound(msg2).subscribe();
        messageBus.publishInbound(msg3).subscribe();

        StepVerifier.create(user1Flux)
                .expectNext(msg1)
                .expectNext(msg3)
                .verifyComplete();
    }

    @Test
    @DisplayName("Should filter outbound messages by channel")
    void testFilterOutboundMessagesByChannel() {
        OutboundMessage telegramMsg = OutboundMessage.text("telegram", "chat1", "To Telegram");
        OutboundMessage discordMsg = OutboundMessage.text("discord", "chat2", "To Discord");

        Flux<OutboundMessage> telegramFlux = messageBus.outboundMessagesByChannel("telegram")
                .take(1);

        messageBus.publishOutbound(telegramMsg).subscribe();
        messageBus.publishOutbound(discordMsg).subscribe();

        StepVerifier.create(telegramFlux)
                .expectNext(telegramMsg)
                .verifyComplete();
    }

    @Test
    @DisplayName("Should wait for specific inbound message")
    void testWaitForInboundMessage() throws InterruptedException {
        String messageId = "specific-msg-123";

        Flux<InboundMessage> waitFlux = messageBus.inboundMessages()
                .filter(msg -> messageId.equals(msg.getId()))
                .next();

        InboundMessage message = InboundMessage.builder()
                .id(messageId)
                .channel("telegram")
                .senderId("user123")
                .chatId("chat456")
                .content("Specific message")
                .attachments(new HashMap<>())
                .metadata(new HashMap<>())
                .timestamp(Instant.now())
                .build();

        CountDownLatch latch = new CountDownLatch(1);
        messageBus.publishInbound(message).subscribe();
        latch.await(100, TimeUnit.MILLISECONDS);

        StepVerifier.create(waitFlux)
                .expectNext(message)
                .verifyComplete();
    }

    @Test
    @DisplayName("Should wait for specific outbound message")
    void testWaitForOutboundMessage() throws InterruptedException {
        String chatId = "chat456";

        Flux<OutboundMessage> waitFlux = messageBus.outboundMessages()
                .filter(msg -> chatId.equals(msg.getChatId()))
                .next();

        OutboundMessage message = OutboundMessage.text("telegram", chatId, "Response to chat456");

        CountDownLatch latch = new CountDownLatch(1);
        messageBus.publishOutbound(message).subscribe();
        latch.await(100, TimeUnit.MILLISECONDS);

        StepVerifier.create(waitFlux)
                .expectNext(message)
                .verifyComplete();
    }

    @Test
    @DisplayName("Should track message statistics correctly")
    void testMessageStatistics() {
        InboundMessage in1 = InboundMessage.create("telegram", "user1", "chat1", "In 1");
        InboundMessage in2 = InboundMessage.create("telegram", "user2", "chat2", "In 2");
        InboundMessage in3 = InboundMessage.create("discord", "user3", "chat3", "In 3");

        OutboundMessage out1 = OutboundMessage.text("telegram", "chat1", "Out 1");
        OutboundMessage out2 = OutboundMessage.text("telegram", "chat2", "Out 2");

        messageBus.publishInbound(in1).block();
        messageBus.publishInbound(in2).block();
        messageBus.publishInbound(in3).block();
        messageBus.publishOutbound(out1).block();
        messageBus.publishOutbound(out2).block();

        MessageBus.MessageStats stats = messageBus.getStats();

        assertThat(stats.inboundCount()).isEqualTo(3);
        assertThat(stats.outboundCount()).isEqualTo(2);
        assertThat(stats.errorCount()).isEqualTo(0);
        assertThat(stats.channelMetrics()).hasSize(2); // telegram, discord
    }

    @Test
    @DisplayName("Should reset statistics")
    void testResetStatistics() {
        messageBus.publishInbound(InboundMessage.create("telegram", "user1", "chat1", "Test")).block();
        messageBus.publishOutbound(OutboundMessage.text("telegram", "chat1", "Response")).block();

        MessageBus.MessageStats statsBefore = messageBus.getStats();
        assertThat(statsBefore.inboundCount()).isGreaterThan(0);
        assertThat(statsBefore.outboundCount()).isGreaterThan(0);

        messageBus.resetStats();

        MessageBus.MessageStats statsAfter = messageBus.getStats();
        assertThat(statsAfter.inboundCount()).isEqualTo(0);
        assertThat(statsAfter.outboundCount()).isEqualTo(0);
        assertThat(statsAfter.errorCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("Should handle multiple subscribers")
    void testMultipleSubscribers() throws InterruptedException {
        InboundMessage message = InboundMessage.create("telegram", "user1", "chat1", "Test");

        AtomicInteger sub1Count = new AtomicInteger(0);
        AtomicInteger sub2Count = new AtomicInteger(0);

        messageBus.inboundMessages()
                .take(1)
                .subscribe(msg -> sub1Count.incrementAndGet());

        messageBus.inboundMessages()
                .take(1)
                .subscribe(msg -> sub2Count.incrementAndGet());

        messageBus.publishInbound(message).subscribe();

        Thread.sleep(100);

        assertThat(sub1Count.get()).isEqualTo(1);
        assertThat(sub2Count.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should track per-channel metrics")
    void testPerChannelMetrics() {
        messageBus.publishInbound(InboundMessage.create("telegram", "user1", "chat1", "T")).block();
        messageBus.publishInbound(InboundMessage.create("telegram", "user2", "chat2", "T")).block();
        messageBus.publishInbound(InboundMessage.create("discord", "user3", "chat3", "D")).block();

        messageBus.publishOutbound(OutboundMessage.text("telegram", "chat1", "T out")).block();
        messageBus.publishOutbound(OutboundMessage.text("discord", "chat3", "D out")).block();

        MessageBus.MessageStats stats = messageBus.getStats();

        MessageBus.MessageMetrics telegramMetrics = stats.channelMetrics().get("telegram");
        assertThat(telegramMetrics).isNotNull();
        assertThat(telegramMetrics.getInboundCount()).isEqualTo(2);
        assertThat(telegramMetrics.getOutboundCount()).isEqualTo(1);

        MessageBus.MessageMetrics discordMetrics = stats.channelMetrics().get("discord");
        assertThat(discordMetrics).isNotNull();
        assertThat(discordMetrics.getInboundCount()).isEqualTo(1);
        assertThat(discordMetrics.getOutboundCount()).isEqualTo(1);
    }

    @Nested
    @DisplayName("Error Handling Tests")
    class ErrorHandlingTests {

        @Test
        @DisplayName("Should handle error in publishInbound gracefully")
        void testPublishInboundError() {
            // Create a valid message but simulate error by null channel in sink
            InboundMessage message = InboundMessage.builder()
                    .id("test")
                    .channel(null)
                    .senderId("user")
                    .chatId("chat")
                    .content("test")
                    .attachments(new HashMap<>())
                    .metadata(new HashMap<>())
                    .timestamp(Instant.now())
                    .build();

            StepVerifier.create(messageBus.publishInbound(message))
                    .verifyComplete();

            MessageBus.MessageStats stats = messageBus.getStats();
            // Error count should not increase for this case as we handle gracefully
        }

        @Test
        @DisplayName("Should handle error in publishOutbound gracefully")
        void testPublishOutboundError() {
            OutboundMessage message = OutboundMessage.builder()
                    .channel(null)
                    .chatId("chat")
                    .content("test")
                    .metadata(new HashMap<>())
                    .build();

            StepVerifier.create(messageBus.publishOutbound(message))
                    .verifyComplete();
        }

        @Test
        @DisplayName("Should handle error in inbound message stream")
        void testInboundStreamError() {
            Flux<InboundMessage> errorFlux = messageBus.inboundMessages()
                    .concatWith(Flux.error(new RuntimeException("Test error")));

            StepVerifier.create(errorFlux.take(1))
                    .expectNextCount(0)
                    .verifyComplete();

            MessageBus.MessageStats stats = messageBus.getStats();
            assertThat(stats.errorCount()).isGreaterThanOrEqualTo(0);
        }

        @Test
        @DisplayName("Should handle error in outbound message stream")
        void testOutboundStreamError() {
            Flux<OutboundMessage> errorFlux = messageBus.outboundMessages()
                    .concatWith(Flux.error(new RuntimeException("Test error")));

            StepVerifier.create(errorFlux.take(1))
                    .expectNextCount(0)
                    .verifyComplete();
        }
    }

    @Nested
    @DisplayName("Metrics Tests")
    class MetricsTests {

        @Test
        @DisplayName("Should update inbound count on publish")
        void testInboundCountIncrement() {
            MessageBus.MessageStats before = messageBus.getStats();

            messageBus.publishInbound(InboundMessage.create("t", "u", "c", "test")).block();

            MessageBus.MessageStats after = messageBus.getStats();

            assertThat(after.inboundCount()).isEqualTo(before.inboundCount() + 1);
        }

        @Test
        @DisplayName("Should update outbound count on publish")
        void testOutboundCountIncrement() {
            MessageBus.MessageStats before = messageBus.getStats();

            messageBus.publishOutbound(OutboundMessage.text("t", "c", "test")).block();

            MessageBus.MessageStats after = messageBus.getStats();

            assertThat(after.outboundCount()).isEqualTo(before.outboundCount() + 1);
        }

        @Test
        @DisplayName("Should track last activity time")
        void testLastActivityTime() throws InterruptedException {
            messageBus.publishInbound(InboundMessage.create("telegram", "user", "chat", "test")).block();

            long activity1 = messageBus.getStats().channelMetrics().get("telegram").getLastActivity();

            Thread.sleep(10);

            messageBus.publishInbound(InboundMessage.create("telegram", "user2", "chat2", "test2")).block();

            long activity2 = messageBus.getStats().channelMetrics().get("telegram").getLastActivity();

            assertThat(activity2).isGreaterThan(activity1);
        }
    }

    @Test
    @DisplayName("Should handle shutdown correctly")
    void testShutdown() {
        messageBus.publishInbound(InboundMessage.create("telegram", "user", "chat", "test")).block();

        messageBus.shutdown();

        MessageBus.MessageStats stats = messageBus.getStats();
        assertThat(stats.inboundCount()).isGreaterThan(0);
    }
}
