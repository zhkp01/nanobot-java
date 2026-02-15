package com.nanobot.cron;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for CronJob
 */
@DisplayName("CronJob Tests")
class CronJobTest {

    @Test
    @DisplayName("Should create cron job using builder")
    void testCreateUsingBuilder() {
        CronJob job = CronJob.builder()
                .id("job-1")
                .name("Test Job")
                .schedule("0 * * * *")
                .command("echo 'Hello'")
                .enabled(true)
                .build();

        assertThat(job).isNotNull();
        assertThat(job.getId()).isEqualTo("job-1");
        assertThat(job.getName()).isEqualTo("Test Job");
        assertThat(job.getSchedule()).isEqualTo("0 * * * *");
        assertThat(job.getCommand()).isEqualTo("echo 'Hello'");
        assertThat(job.isEnabled()).isTrue();
    }

    @Test
    @DisplayName("Should create cron job using create factory method")
    void testCreateUsingFactoryMethod() {
        CronJob job = CronJob.create(
                "Daily Backup",
                "backup.sh",
                "0 2 * * *"
        );

        assertThat(job).isNotNull();
        assertThat(job.getName()).isEqualTo("Daily Backup");
        assertThat(job.getCommand()).isEqualTo("backup.sh");
        assertThat(job.getSchedule()).isEqualTo("0 2 * * *");
        assertThat(job.isEnabled()).isTrue();
        assertThat(job.getExecutionCount()).isEqualTo(0);
        assertThat(job.getLastSuccess()).isTrue();
        assertThat(job.getId()).isNotEmpty();
    }

    @Test
    @DisplayName("Should handle no-args constructor")
    void testNoArgsConstructor() {
        CronJob job = new CronJob();

        assertThat(job).isNotNull();
        assertThat(job.getId()).isNull();
        assertThat(job.getName()).isNull();
        assertThat(job.isEnabled()).isFalse();
    }

    @Test
    @DisplayName("Should handle all-args constructor")
    void testAllArgsConstructor() {
        Instant now = Instant.now();
        Map<String, Object> metadata = Map.of("key", "value");

        CronJob job = new CronJob(
                "job-id",
                "Test Job",
                "0 * * * *",
                "command.sh",
                "telegram",
                "chat123",
                true,
                now,
                now,
                now.plusSeconds(3600),
                5,
                "Success",
                null,
                true,
                metadata
        );

        assertThat(job.getId()).isEqualTo("job-id");
        assertThat(job.getName()).isEqualTo("Test Job");
        assertThat(job.getSchedule()).isEqualTo("0 * * * *");
        assertThat(job.getCommand()).isEqualTo("command.sh");
        assertThat(job.getChannel()).isEqualTo("telegram");
        assertThat(job.getChatId()).isEqualTo("chat123");
        assertThat(job.isEnabled()).isTrue();
        assertThat(job.getCreatedAt()).isEqualTo(now);
        assertThat(job.getExecutionCount()).isEqualTo(5);
        assertThat(job.getLastResult()).isEqualTo("Success");
        assertThat(job.isLastSuccess()).isTrue();
    }

    @Test
    @DisplayName("Should support setters for all fields")
    void testSetters() {
        CronJob job = new CronJob();

        job.setId("new-id");
        job.setName("New Job");
        job.setSchedule("0 0 * * *");
        job.setCommand("new-command");
        job.setChannel("discord");
        job.setChatId("channel456");
        job.setEnabled(false);
        job.setExecutionCount(10);
        job.setLastResult("Result");
        job.setLastError("Error");
        job.setLastSuccess(false);

        assertThat(job.getId()).isEqualTo("new-id");
        assertThat(job.getName()).isEqualTo("New Job");
        assertThat(job.getSchedule()).isEqualTo("0 0 * * *");
        assertThat(job.getCommand()).isEqualTo("new-command");
        assertThat(job.getChannel()).isEqualTo("discord");
        assertThat(job.getChatId()).isEqualTo("channel456");
        assertThat(job.isEnabled()).isFalse();
        assertThat(job.getExecutionCount()).isEqualTo(10);
        assertThat(job.getLastResult()).isEqualTo("Result");
        assertThat(job.getLastError()).isEqualTo("Error");
        assertThat(job.isLastSuccess()).isFalse();
    }

    @Test
    @DisplayName("Should get display name")
    void testGetDisplayName() {
        CronJob jobWithCommand = CronJob.builder()
                .name("Named Job")
                .command("script.sh")
                .build();

        CronJob jobWithoutName = CronJob.builder()
                .name("")
                .command("script.sh")
                .build();

        CronJob jobWithNullName = CronJob.builder()
                .name(null)
                .command("script.sh")
                .build();

        assertThat(jobWithCommand.getDisplayName()).isEqualTo("Named Job");
        assertThat(jobWithoutName.getDisplayName()).isEqualTo("script.sh");
        assertThat(jobWithNullName.getDisplayName()).isEqualTo("script.sh");
    }

    @Test
    @DisplayName("Should check if job should run")
    void testShouldRun() {
        Instant past = Instant.now().minusSeconds(60);

        CronJob enabledReady = CronJob.builder()
                .enabled(true)
                .nextRun(past)
                .build();

        CronJob enabledNotReady = CronJob.builder()
                .enabled(true)
                .nextRun(Instant.now().plusSeconds(60))
                .build();

        CronJob disabled = CronJob.builder()
                .enabled(false)
                .nextRun(past)
                .build();

        CronJob noNextRun = CronJob.builder()
                .enabled(true)
                .build();

        assertThat(enabledReady.shouldRun()).isTrue();
        assertThat(enabledNotReady.shouldRun()).isFalse();
        assertThat(disabled.shouldRun()).isFalse();
        assertThat(noNextRun.shouldRun()).isFalse();
    }

    @Test
    @DisplayName("Should serialize to JSON")
    void testToJson() {
        CronJob job = CronJob.create("Test", "command", "0 * * * *");

        String json = job.toJson();

        assertThat(json).isNotNull();
        assertThat(json).contains("Test");
        assertThat(json).contains("command");
        assertThat(json).contains("0 * * * *");
    }

    @Test
    @DisplayName("Should deserialize from JSON")
    void testFromJson() {
        String json = """
                {
                    "id": "job-123",
                    "name": "Test Job",
                    "schedule": "0 * * * *",
                    "command": "echo hello",
                    "enabled": true,
                    "execution_count": 5,
                    "last_success": true
                }
                """;

        CronJob job = CronJob.fromJson(json);

        assertThat(job).isNotNull();
        assertThat(job.getId()).isEqualTo("job-123");
        assertThat(job.getName()).isEqualTo("Test Job");
        assertThat(job.getSchedule()).isEqualTo("0 * * * *");
        assertThat(job.getCommand()).isEqualTo("echo hello");
        assertThat(job.isEnabled()).isTrue();
        assertThat(job.getExecutionCount()).isEqualTo(5);
        assertThat(job.isLastSuccess()).isTrue();
    }

    @Test
    @DisplayName("Should handle invalid JSON")
    void testInvalidJson() {
        assertThatThrownBy(() -> CronJob.fromJson("invalid json"))
                .isInstanceOf(RuntimeException.class);
    }

    @Nested
    @DisplayName("Channel Configuration Tests")
    class ChannelConfigurationTests {

        @Test
        @DisplayName("Should handle channel configuration")
        void testChannelConfiguration() {
            CronJob job = CronJob.builder()
                    .name("Telegram Job")
                    .command("notify.sh")
                    .channel("telegram")
                    .chatId("chat123")
                    .build();

            assertThat(job.getChannel()).isEqualTo("telegram");
            assertThat(job.getChatId()).isEqualTo("chat123");
        }

        @Test
        @DisplayName("Should handle different channels")
        void testDifferentChannels() {
            String[] channels = {"telegram", "discord", "slack", "feishu", "whatsapp"};

            for (String channel : channels) {
                CronJob job = CronJob.builder()
                        .name(channel + " job")
                        .command("script.sh")
                        .channel(channel)
                        .chatId("test")
                        .build();

                assertThat(job.getChannel()).isEqualTo(channel);
            }
        }

        @Test
        @DisplayName("Should handle null channel")
        void testNullChannel() {
            CronJob job = CronJob.builder()
                    .name("No channel job")
                    .command("script.sh")
                    .channel(null)
                    .chatId(null)
                    .build();

            assertThat(job.getChannel()).isNull();
            assertThat(job.getChatId()).isNull();
        }
    }

    @Nested
    @DisplayName("Execution Tracking Tests")
    class ExecutionTrackingTests {

        @Test
        @DisplayName("Should track execution count")
        void testExecutionCount() {
            CronJob job = CronJob.create("Test", "cmd", "0 * * * *");

            assertThat(job.getExecutionCount()).isEqualTo(0);

            job.setExecutionCount(1);
            assertThat(job.getExecutionCount()).isEqualTo(1);

            job.setExecutionCount(5);
            assertThat(job.getExecutionCount()).isEqualTo(5);
        }

        @Test
        @DisplayName("Should track last run time")
        void testLastRunTime() {
            CronJob job = CronJob.create("Test", "cmd", "0 * * * *");

            assertThat(job.getLastRun()).isNull();

            Instant now = Instant.now();
            job.setLastRun(now);

            assertThat(job.getLastRun()).isEqualTo(now);
        }

        @Test
        @DisplayName("Should track next run time")
        void testNextRunTime() {
            CronJob job = CronJob.create("Test", "cmd", "0 * * * *");

            Instant next = Instant.now().plusSeconds(3600);
            job.setNextRun(next);

            assertThat(job.getNextRun()).isEqualTo(next);
        }

        @Test
        @DisplayName("Should track execution result")
        void testExecutionResult() {
            CronJob job = CronJob.create("Test", "cmd", "0 * * * *");

            job.setLastResult("Execution successful");
            job.setLastError(null);
            job.setLastSuccess(true);

            assertThat(job.getLastResult()).isEqualTo("Execution successful");
            assertThat(job.getLastError()).isNull();
            assertThat(job.isLastSuccess()).isTrue();

            job.setLastError("Failed with error");
            job.setLastSuccess(false);

            assertThat(job.getLastError()).isEqualTo("Failed with error");
            assertThat(job.isLastSuccess()).isFalse();
        }
    }

    @Nested
    @DisplayName("Metadata Tests")
    class MetadataTests {

        @Test
        @DisplayName("Should handle metadata")
        void testMetadata() {
            Map<String, Object> metadata = Map.of(
                    "owner", "admin",
                    "priority", "high",
                    "tags", List.of("backup", "daily")
            );

            CronJob job = CronJob.builder()
                    .name("Job with metadata")
                    .command("script.sh")
                    .metadata(metadata)
                    .build();

            assertThat(job.getMetadata()).isNotNull();
            assertThat(job.getMetadata()).containsEntry("owner", "admin");
            assertThat(job.getMetadata()).containsEntry("priority", "high");
        }

        @Test
        @DisplayName("Should handle empty metadata")
        void testEmptyMetadata() {
            CronJob job = CronJob.builder()
                    .name("Job")
                    .command("script.sh")
                    .metadata(Map.of())
                    .build();

            assertThat(job.getMetadata()).isNotNull();
            assertThat(job.getMetadata()).isEmpty();
        }

        @Test
        @DisplayName("Should handle null metadata")
        void testNullMetadata() {
            CronJob job = CronJob.builder()
                    .name("Job")
                    .command("script.sh")
                    .metadata(null)
                    .build();

            assertThat(job.getMetadata()).isNull();
        }
    }

    @Test
    @DisplayName("Should handle special cron expressions")
    void testSpecialCronExpressions() {
        String[] specialExpressions = {
                "@yearly",
                "@monthly",
                "@weekly",
                "@daily",
                "@hourly",
                "@reboot",
                "0 * * * *",
                "*/5 * * * *",
                "0 0 * * *",
                "0 0 * * 0",
                "0 0 1 * *"
        };

        for (String expr : specialExpressions) {
            CronJob job = CronJob.builder()
                    .name("Job with " + expr)
                    .command("script.sh")
                    .schedule(expr)
                    .build();

            assertThat(job.getSchedule()).isEqualTo(expr);
        }
    }

    @Test
    @DisplayName("Should handle job with null creation time")
    void testNullCreationTime() {
        CronJob job = CronJob.builder()
                .name("Job")
                .command("script.sh")
                .createdAt(null)
                .build();

        assertThat(job.getCreatedAt()).isNull();
    }

    @Test
    @DisplayName("Should handle job ID generation")
    void testIdGeneration() {
        CronJob job1 = CronJob.create("Job1", "cmd1", "0 * * * *");
        CronJob job2 = CronJob.create("Job2", "cmd2", "0 * * * *");

        assertThat(job1.getId()).isNotEmpty();
        assertThat(job2.getId()).isNotEmpty();
        assertThat(job1.getId()).isNotEqualTo(job2.getId());
    }

    @Test
    @DisplayName("Should handle empty command")
    void testEmptyCommand() {
        CronJob job = CronJob.builder()
                .name("Empty command job")
                .command("")
                .build();

        assertThat(job.getCommand()).isEmpty();
    }

    @Test
    @DisplayName("Should handle empty schedule")
    void testEmptySchedule() {
        CronJob job = CronJob.builder()
                .name("Empty schedule job")
                .schedule("")
                .command("script.sh")
                .build();

        assertThat(job.getSchedule()).isEmpty();
    }

    @Test
    @DisplayName("Should toggle enabled state")
    void testToggleEnabled() {
        CronJob job = CronJob.create("Test", "cmd", "0 * * * *");

        assertThat(job.isEnabled()).isTrue();

        job.setEnabled(false);
        assertThat(job.isEnabled()).isFalse();

        job.setEnabled(true);
        assertThat(job.isEnabled()).isTrue();
    }
}
