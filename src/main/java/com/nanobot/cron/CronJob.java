package com.nanobot.cron;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Cron job entity
 * Represents a scheduled task
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CronJob {

    /**
     * Unique job ID
     */
    @JsonProperty("id")
    private String id;

    /**
     * Job name
     */
    @JsonProperty("name")
    private String name;

    /**
     * Cron expression (e.g., "0 * * * *" for hourly)
     */
    @JsonProperty("schedule")
    private String schedule;

    /**
     * Command or action to execute
     */
    @JsonProperty("command")
    private String command;

    /**
     * Channel to send results to
     */
    @JsonProperty("channel")
    private String channel;

    /**
     * Chat ID to send results to
     */
    @JsonProperty("chat_id")
    private String chatId;

    /**
     * Whether the job is enabled
     */
    @JsonProperty("enabled")
    private boolean enabled;

    /**
     * Job creation time
     */
    @JsonProperty("created_at")
    private Instant createdAt;

    /**
     * Last execution time
     */
    @JsonProperty("last_run")
    private Instant lastRun;

    /**
     * Next scheduled execution time
     */
    @JsonProperty("next_run")
    private Instant nextRun;

    /**
     * Number of times executed
     */
    @JsonProperty("execution_count")
    private int executionCount;

    /**
     * Last execution result
     */
    @JsonProperty("last_result")
    private String lastResult;

    /**
     * Last execution error (if any)
     */
    @JsonProperty("last_error")
    private String lastError;

    /**
     * Whether the last execution succeeded
     */
    @JsonProperty("last_success")
    private boolean lastSuccess;

    /**
     * Additional metadata
     */
    @JsonProperty("metadata")
    private java.util.Map<String, Object> metadata;

    /**
     * Get a display name for the job
     */
    public String getDisplayName() {
        return name != null && !name.isEmpty() ? name : command;
    }

    /**
     * Check if job should run now
     */
    public boolean shouldRun() {
        return enabled && nextRun != null && nextRun.isBefore(Instant.now());
    }

    /**
     * Create a new cron job with defaults
     */
    public static CronJob create(String name, String command, String schedule) {
        return CronJob.builder()
                .id(java.util.UUID.randomUUID().toString())
                .name(name)
                .command(command)
                .schedule(schedule)
                .enabled(true)
                .createdAt(Instant.now())
                .executionCount(0)
                .lastSuccess(true)
                .build();
    }

    /**
     * Convert job to JSON
     */
    public String toJson() {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            return mapper.writeValueAsString(this);
        } catch (Exception e) {
            return "{}";
        }
    }

    /**
     * Create job from JSON
     */
    public static CronJob fromJson(String json) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            return mapper.readValue(json, CronJob.class);
        } catch (Exception e) {
            throw new RuntimeException("Invalid job JSON", e);
        }
    }
}
