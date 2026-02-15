package com.nanobot.session;

import com.nanobot.llm.ChatMessage;
import com.nanobot.llm.LLMProvider.ChatRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for Session
 */
@DisplayName("Session Tests")
class SessionTest {

    private static final String SESSION_ID = "session-123";
    private Session session;

    @BeforeEach
    void setUp() {
        session = new Session(SESSION_ID);
    }

    @Test
    @DisplayName("Should create session with ID")
    void testCreateSession() {
        assertThat(session.getSessionId()).isEqualTo(SESSION_ID);
        assertThat(session.getHistory()).isEmpty();
        assertThat(session.getCreatedAt()).isNotNull();
        assertThat(session.getLastActivity()).isNotNull();
        assertThat(session.getMessageCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("Should add message to history")
    void testAddMessage() {
        ChatMessage message = ChatMessage.user("Hello");

        session.addMessage(message);

        assertThat(session.getMessageCount()).isEqualTo(1);
        assertThat(session.getLastMessage()).isEqualTo(message);
        assertThat(session.getLastActivity()).isNotNull();
    }

    @Test
    @DisplayName("Should add multiple messages to history")
    void testAddMultipleMessages() {
        ChatMessage msg1 = ChatMessage.user("Hello");
        ChatMessage msg2 = ChatMessage.assistant("Hi there!");
        ChatMessage msg3 = ChatMessage.user("How are you?");

        session.addMessage(msg1);
        session.addMessage(msg2);
        session.addMessage(msg3);

        assertThat(session.getMessageCount()).isEqualTo(3);
        assertThat(session.getHistory()).containsExactly(msg1, msg2, msg3);
    }

    @Test
    @DisplayName("Should get recent messages with count limit")
    void testGetRecentHistory() {
        for (int i = 1; i <= 10; i++) {
            session.addMessage(ChatMessage.user("Message " + i));
        }

        List<ChatMessage> recent = session.getRecentHistory(3);

        assertThat(recent).hasSize(3);
        assertThat(recent.get(0).getContent()).isEqualTo("Message 8");
        assertThat(recent.get(1).getContent()).isEqualTo("Message 9");
        assertThat(recent.get(2).getContent()).isEqualTo("Message 10");
    }

    @Test
    @DisplayName("Should get recent messages when count exceeds history size")
    void testGetRecentHistoryExceedsSize() {
        session.addMessage(ChatMessage.user("Message 1"));
        session.addMessage(ChatMessage.user("Message 2"));

        List<ChatMessage> recent = session.getRecentHistory(10);

        assertThat(recent).hasSize(2);
        assertThat(recent).containsExactlyElementsOf(session.getHistory());
    }

    @Test
    @DisplayName("Should get all history")
    void testGetHistory() {
        ChatMessage msg1 = ChatMessage.user("Hello");
        ChatMessage msg2 = ChatMessage.assistant("Hi!");
        ChatMessage msg3 = ChatMessage.user("How are you?");

        session.addMessage(msg1);
        session.addMessage(msg2);
        session.addMessage(msg3);

        List<ChatMessage> history = session.getHistory();

        assertThat(history).hasSize(3);
        assertThat(history).containsExactly(msg1, msg2, msg3);
    }

    @Test
    @DisplayName("Should get last message")
    void testGetLastMessage() {
        ChatMessage msg1 = ChatMessage.user("First");
        ChatMessage msg2 = ChatMessage.assistant("Second");
        ChatMessage msg3 = ChatMessage.user("Last");

        session.addMessage(msg1);
        session.addMessage(msg2);
        session.addMessage(msg3);

        assertThat(session.getLastMessage()).isEqualTo(msg3);
    }

    @Test
    @DisplayName("Should return null for last message when history is empty")
    void testGetLastMessageEmpty() {
        assertThat(session.getLastMessage()).isNull();
    }

    @Test
    @DisplayName("Should clear message history")
    void testClear() {
        session.addMessage(ChatMessage.user("Message 1"));
        session.addMessage(ChatMessage.user("Message 2"));

        assertThat(session.getMessageCount()).isEqualTo(2);

        session.clear();

        assertThat(session.getMessageCount()).isEqualTo(0);
        assertThat(session.getHistory()).isEmpty();
    }

    @Test
    @DisplayName("Should trim history when exceeding max size")
    void testTrimHistory() {
        session.setMaxHistorySize(5);

        for (int i = 1; i <= 10; i++) {
            session.addMessage(ChatMessage.user("Message " + i));
        }

        assertThat(session.getMessageCount()).isEqualTo(5);
        assertThat(session.getHistory().get(0).getContent()).isEqualTo("Message 6");
        assertThat(session.getHistory().get(4).getContent()).isEqualTo("Message 10");
    }

    @Test
    @DisplayName("Should check if session is expired")
    void testIsExpired() {
        Session shortSession = new Session("short");

        // Fresh session should not be expired
        assertThat(shortSession.isExpired(60)).isFalse();
    }

    @Test
    @DisplayName("Should check if session is active")
    void testIsActive() {
        Session activeSession = new Session("active");

        // Fresh session should be active
        assertThat(activeSession.isActive(60)).isTrue();
    }

    @Test
    @DisplayName("Should get message count by role")
    void testGetMessageCountByRole() {
        session.addMessage(ChatMessage.system("System prompt"));
        session.addMessage(ChatMessage.user("User 1"));
        session.addMessage(ChatMessage.user("User 2"));
        session.addMessage(ChatMessage.assistant("Assistant 1"));
        session.addMessage(ChatMessage.assistant("Assistant 2"));
        session.addMessage(ChatMessage.assistant("Assistant 3"));

        assertThat(session.getMessageCount(ChatRole.USER)).isEqualTo(2);
        assertThat(session.getMessageCount(ChatRole.ASSISTANT)).isEqualTo(3);
        assertThat(session.getMessageCount(ChatRole.SYSTEM)).isEqualTo(1);
    }

    @Test
    @DisplayName("Should get session duration")
    void testGetDurationSeconds() {
        Session newSession = new Session("duration");

        long duration = newSession.getDurationSeconds();

        assertThat(duration).isGreaterThanOrEqualTo(0);
    }

    @Test
    @DisplayName("Should check if session is for specific user")
    void testIsForUser() {
        session.setUserId("user123");

        assertThat(session.isForUser("user123")).isTrue();
        assertThat(session.isForUser("user456")).isFalse();
    }

    @Test
    @DisplayName("Should check if session is for specific channel")
    void testIsForChannel() {
        session.setChannel("telegram");

        assertThat(session.isForChannel("telegram")).isTrue();
        assertThat(session.isForChannel("discord")).isFalse();
    }

    @Test
    @DisplayName("Should get session summary")
    void testGetSummary() {
        session.setChannel("telegram");
        session.setUserName("TestUser");
        session.addMessage(ChatMessage.user("Message 1"));

        String summary = session.getSummary();

        assertThat(summary).contains(SESSION_ID);
        assertThat(summary).contains("telegram");
        assertThat(summary).contains("TestUser");
        assertThat(summary).contains("1");
    }

    @Test
    @DisplayName("Should handle metadata")
    void testMetadata() {
        session.setMetadata("key1", "value1");
        session.setMetadata("key2", 123);
        session.setMetadata("key3", true);

        assertThat(session.getMetadata("key1")).isEqualTo("value1");
        assertThat(session.getMetadata("key2")).isEqualTo(123);
        assertThat(session.getMetadata("key3")).isEqualTo(true);
        assertThat(session.getMetadata("nonexistent")).isNull();
    }

    @Test
    @DisplayName("Should serialize to JSON")
    void testToJson() {
        session.setChannel("telegram");
        session.setUserId("user123");
        session.setUserName("TestUser");
        session.addMessage(ChatMessage.user("Test message"));

        String json = session.toJson();

        assertThat(json).isNotEmpty();
        assertThat(json).contains(SESSION_ID);
        assertThat(json).contains("telegram");
        assertThat(json).contains("TestUser");
    }

    @Test
    @DisplayName("Should deserialize from JSON")
    void testFromJson() {
        String json = """
                {
                    "sessionId": "json-session",
                    "channel": "discord",
                    "userId": "user456",
                    "userName": "DiscordUser",
                    "history": [
                        {
                            "role": "USER",
                            "content": "Test message"
                        }
                    ]
                }
                """;

        Session parsedSession = Session.fromJson(json);

        assertThat(parsedSession.getSessionId()).isEqualTo("json-session");
        assertThat(parsedSession.getChannel()).isEqualTo("discord");
        assertThat(parsedSession.getUserId()).isEqualTo("user456");
        assertThat(parsedSession.getUserName()).isEqualTo("DiscordUser");
        assertThat(parsedSession.getHistory()).hasSize(1);
    }

    @Test
    @DisplayName("Should handle maxHistorySize setter")
    void testMaxHistorySizeSetter() {
        session.setMaxHistorySize(3);

        for (int i = 1; i <= 5; i++) {
            session.addMessage(ChatMessage.user("Msg " + i));
        }

        assertThat(session.getMessageCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("Should handle null content in message")
    void testNullContentMessage() {
        ChatMessage message = ChatMessage.user(null);

        session.addMessage(message);

        assertThat(session.getMessageCount()).isEqualTo(1);
        assertThat(session.getLastMessage().getContent()).isNull();
    }

    @Test
    @DisplayName("Should update last activity on message add")
    void testUpdateLastActivity() throws InterruptedException {
        Instant firstActivity = session.getLastActivity();

        Thread.sleep(10);

        session.addMessage(ChatMessage.user("New message"));

        Instant secondActivity = session.getLastActivity();

        assertThat(secondActivity).isAfter(firstActivity);
    }

    @Nested
    @DisplayName("Message Role Tests")
    class MessageRoleTests {

        @Test
        @DisplayName("Should count system messages")
        void testCountSystemMessages() {
            session.addMessage(ChatMessage.system("System 1"));
            session.addMessage(ChatMessage.system("System 2"));
            session.addMessage(ChatMessage.user("User"));

            assertThat(session.getMessageCount(ChatRole.SYSTEM)).isEqualTo(2);
        }

        @Test
        @DisplayName("Should count user messages")
        void testCountUserMessages() {
            session.addMessage(ChatMessage.user("User 1"));
            session.addMessage(ChatMessage.user("User 2"));
            session.addMessage(ChatMessage.assistant("Assistant"));

            assertThat(session.getMessageCount(ChatRole.USER)).isEqualTo(2);
        }

        @Test
        @DisplayName("Should count assistant messages")
        void testCountAssistantMessages() {
            session.addMessage(ChatMessage.assistant("Assistant 1"));
            session.addMessage(ChatMessage.assistant("Assistant 2"));
            session.addMessage(ChatMessage.user("User"));

            assertThat(session.getMessageCount(ChatRole.ASSISTANT)).isEqualTo(2);
        }

        @Test
        @DisplayName("Should count tool messages")
        void testCountToolMessages() {
            session.addMessage(ChatMessage.tool("tool1", "result"));
            session.addMessage(ChatMessage.tool("tool2", "result2"));
            session.addMessage(ChatMessage.user("User"));

            assertThat(session.getMessageCount(ChatRole.TOOL)).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("Edge Cases Tests")
    class EdgeCasesTests {

        @Test
        @DisplayName("Should handle empty content message")
        void testEmptyContentMessage() {
            session.addMessage(ChatMessage.user(""));
            session.addMessage(ChatMessage.assistant(""));

            assertThat(session.getMessageCount()).isEqualTo(2);
        }

        @Test
        @DisplayName("Should handle very long content")
        void testLongContent() {
            String longContent = "A".repeat(10000);
            session.addMessage(ChatMessage.user(longContent));

            assertThat(session.getMessageCount()).isEqualTo(1);
            assertThat(session.getLastMessage().getContent()).hasSize(10000);
        }

        @Test
        @DisplayName("Should handle zero maxHistorySize")
        void testZeroMaxHistorySize() {
            session.setMaxHistorySize(0);

            session.addMessage(ChatMessage.user("Test"));

            // Messages should be trimmed immediately
            assertThat(session.getMessageCount()).isEqualTo(0);
        }

        @Test
        @DisplayName("Should handle negative timeout for expiration")
        void testNegativeTimeout() {
            // Should handle gracefully, treat as always expired
            assertThat(session.isExpired(-1)).isTrue();
        }
    }

    @Test
    @DisplayName("Should verify history is thread-safe")
    void testThreadSafeHistory() throws InterruptedException {
        int threadCount = 10;
        int messagesPerThread = 10;

        List<Thread> threads = new ArrayList<>();

        for (int t = 0; t < threadCount; t++) {
            final int threadId = t;
            Thread thread = new Thread(() -> {
                for (int i = 0; i < messagesPerThread; i++) {
                    session.addMessage(ChatMessage.user("Thread " + threadId + " Msg " + i));
                }
            });
            threads.add(thread);
            thread.start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        assertThat(session.getMessageCount()).isEqualTo(threadCount * messagesPerThread);
    }

    @Test
    @DisplayName("Should handle all chat roles")
    void testAllChatRoles() {
        session.addMessage(ChatMessage.system("System"));
        session.addMessage(ChatMessage.user("User"));
        session.addMessage(ChatMessage.assistant("Assistant"));
        session.addMessage(ChatMessage.tool("tool", "result"));

        assertThat(session.getMessageCount()).isEqualTo(4);
        assertThat(session.getMessageCount(ChatRole.SYSTEM)).isEqualTo(1);
        assertThat(session.getMessageCount(ChatRole.USER)).isEqualTo(1);
        assertThat(session.getMessageCount(ChatRole.ASSISTANT)).isEqualTo(1);
        assertThat(session.getMessageCount(ChatRole.TOOL)).isEqualTo(1);
    }
}
