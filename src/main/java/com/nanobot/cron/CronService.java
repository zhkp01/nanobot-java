package com.nanobot.cron;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nanobot.agent.tools.ShellTool;
import com.nanobot.bus.MessageBus;
import com.nanobot.bus.OutboundMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Service for managing cron jobs
 * Handles job scheduling, execution, and persistence
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CronService {

    private final MessageBus messageBus;
    private final ShellTool shellTool;

    private final Map<String, CronJob> jobs = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private Path jobsPath;

    @PostConstruct
    public void initialize() {
        log.info("Initializing Cron Service...");

        jobsPath = Paths.get("./data/cron-jobs.json").toAbsolutePath();

        try {
            Files.createDirectories(jobsPath.getParent());
            loadJobs();
        } catch (IOException e) {
            log.error("Failed to initialize cron jobs storage", e);
        }

        log.info("Cron Service initialized with {} jobs", jobs.size());
    }

    /**
     * Add a new cron job
     */
    public void addJob(CronJob job) {
        jobs.put(job.getId(), job);
        updateNextRun(job);
        saveJobs();
        log.info("Added cron job: {} (ID: {})", job.getName(), job.getId());
    }

    /**
     * Remove a cron job
     */
    public boolean removeJob(String jobId) {
        CronJob removed = jobs.remove(jobId);
        if (removed != null) {
            saveJobs();
            log.info("Removed cron job: {} (ID: {})", removed.getName(), jobId);
            return true;
        }
        return false;
    }

    /**
     * Get a job by ID
     */
    public Optional<CronJob> getJob(String jobId) {
        return Optional.ofNullable(jobs.get(jobId));
    }

    /**
     * Get all jobs
     */
    public List<CronJob> getAllJobs() {
        return new ArrayList<>(jobs.values());
    }

    /**
     * Get enabled jobs
     */
    public List<CronJob> getEnabledJobs() {
        return jobs.values().stream()
                .filter(CronJob::isEnabled)
                .collect(Collectors.toList());
    }

    /**
     * Pause a job
     */
    public boolean pauseJob(String jobId) {
        CronJob job = jobs.get(jobId);
        if (job != null) {
            job.setEnabled(false);
            saveJobs();
            return true;
        }
        return false;
    }

    /**
     * Resume a job
     */
    public boolean resumeJob(String jobId) {
        CronJob job = jobs.get(jobId);
        if (job != null) {
            job.setEnabled(true);
            updateNextRun(job);
            saveJobs();
            return true;
        }
        return false;
    }

    /**
     * Update a job
     */
    public boolean updateJob(String jobId, String name, String command, String schedule) {
        CronJob job = jobs.get(jobId);
        if (job != null) {
            if (name != null) job.setName(name);
            if (command != null) job.setCommand(command);
            if (schedule != null) {
                job.setSchedule(schedule);
                updateNextRun(job);
            }
            saveJobs();
            return true;
        }
        return false;
    }

    /**
     * Check and execute due jobs (scheduled)
     */
    @Scheduled(fixedRate = 60000) // Every minute
    public void checkAndExecuteJobs() {
        log.trace("Checking for due cron jobs...");

        List<CronJob> dueJobs = jobs.values().stream()
                .filter(CronJob::shouldRun)
                .toList();

        for (CronJob job : dueJobs) {
            executeJob(job);
        }

        if (!dueJobs.isEmpty()) {
            log.debug("Executed {} due cron jobs", dueJobs.size());
        }
    }

    /**
     * Execute a cron job
     */
    private void executeJob(CronJob job) {
        log.info("Executing cron job: {} (ID: {})", job.getName(), job.getId());

        try {
            // Execute the command
            String result = shellTool.execute(job.getCommand()).block();

            job.setLastRun(Instant.now());
            job.setExecutionCount(job.getExecutionCount() + 1);
            job.setLastResult(result);
            job.setLastError(null);
            job.setLastSuccess(true);

            // Update next run time
            updateNextRun(job);

            log.info("Cron job executed successfully: {}", job.getName());

            // Send result to channel if configured
            if (job.getChannel() != null && job.getChatId() != null) {
                String message = String.format("Cron job '%s' executed.\n\nResult:\n%s",
                        job.getName(),
                        result != null && !result.isEmpty() ? result : "No output");

                OutboundMessage outbound = OutboundMessage.text(
                        job.getChannel(),
                        job.getChatId(),
                        message
                );

                messageBus.publishOutbound(outbound).subscribe();
            }

        } catch (Exception e) {
            log.error("Error executing cron job: {}", job.getName(), e);

            job.setLastRun(Instant.now());
            job.setExecutionCount(job.getExecutionCount() + 1);
            job.setLastError(e.getMessage());
            job.setLastSuccess(false);

            updateNextRun(job);

            // Send error notification
            if (job.getChannel() != null && job.getChatId() != null) {
                String message = String.format("Cron job '%s' failed.\n\nError: %s",
                        job.getName(),
                        e.getMessage());

                OutboundMessage outbound = OutboundMessage.text(
                        job.getChannel(),
                        job.getChatId(),
                        message
                );

                messageBus.publishOutbound(outbound).subscribe();
            }
        }

        saveJobs();
    }

    /**
     * Update the next run time for a job
     */
    private void updateNextRun(CronJob job) {
        try {
            Instant nextRun = parseCronExpression(job.getSchedule());
            job.setNextRun(nextRun);
            log.trace("Next run for job {}: {}", job.getName(), nextRun);
        } catch (Exception e) {
            log.error("Failed to parse cron expression for job {}: {}",
                    job.getName(), job.getSchedule());
            job.setEnabled(false);
        }
    }

    /**
     * Parse a cron expression and get next execution time
     * Simplified implementation - supports standard 5-part cron expressions
     */
    private Instant parseCronExpression(String cronExpression) {
        String[] parts = cronExpression.split("\\s+");
        if (parts.length != 5 && parts.length != 6) {
            throw new IllegalArgumentException("Invalid cron expression: " + cronExpression);
        }

        // Parse minutes, hours, day of month, month, day of week
        // This is a simplified implementation
        // For production, use a library like quartz-scheduler or cron-utils

        ZonedDateTime now = ZonedDateTime.now(ZoneId.systemDefault());

        // Simple patterns for common schedules
        String schedule = cronExpression.trim();
        return switch (schedule) {
            case "@yearly", "0 0 1 1 *" -> now.plusYears(1).withMonth(1).withDayOfMonth(1)
                    .withHour(0).withMinute(0).withSecond(0).toInstant();
            case "@monthly" -> now.plusMonths(1).withDayOfMonth(1)
                    .withHour(0).withMinute(0).withSecond(0).toInstant();
            case "@weekly" -> now.plusWeeks(1)
                    .withHour(0).withMinute(0).withSecond(0).toInstant();
            case "@daily", "0 0 * * *" -> now.plusDays(1)
                    .withHour(0).withMinute(0).withSecond(0).toInstant();
            case "@hourly", "0 * * * *" -> now.plusHours(1)
                    .withMinute(0).withSecond(0).toInstant();
            default -> {
                // For other patterns, estimate based on first part (minute)
                try {
                    int minute = Integer.parseInt(parts[0]);
                    ZonedDateTime next = now.plusHours(1).withMinute(minute).withSecond(0);
                    if (next.isBefore(now)) {
                        next = next.plusHours(1);
                    }
                    yield next.toInstant();
                } catch (NumberFormatException e) {
                    // Default to hourly
                    yield now.plusHours(1).toInstant();
                }
            }
        };
    }

    /**
     * Validate a cron expression
     */
    public boolean isValidCronExpression(String expression) {
        if (expression == null || expression.isEmpty()) {
            return false;
        }

        // Check for special keywords
        if (Set.of("@yearly", "@monthly", "@weekly", "@daily", "@hourly", "@annually", "@reboot")
                .contains(expression.trim())) {
            return true;
        }

        // Check standard 5 or 6 part format
        String[] parts = expression.split("\\s+");
        return parts.length == 5 || parts.length == 6;
    }

    /**
     * Save jobs to file
     */
    private void saveJobs() {
        try {
            if (!Files.exists(jobsPath.getParent())) {
                Files.createDirectories(jobsPath.getParent());
            }

            String json = objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValueAsString(new ArrayList<>(jobs.values()));
            Files.writeString(jobsPath, json);
            log.trace("Saved {} cron jobs to file", jobs.size());

        } catch (IOException e) {
            log.error("Failed to save cron jobs", e);
        }
    }

    /**
     * Load jobs from file
     */
    private void loadJobs() {
        try {
            if (!Files.exists(jobsPath)) {
                return;
            }

            String json = Files.readString(jobsPath);
            List<CronJob> loadedJobs = objectMapper.readValue(json,
                    new com.fasterxml.jackson.core.type.TypeReference<List<CronJob>>() {});

            for (CronJob job : loadedJobs) {
                jobs.put(job.getId(), job);
                updateNextRun(job);
            }

            log.info("Loaded {} cron jobs from file", jobs.size());

        } catch (IOException e) {
            log.error("Failed to load cron jobs", e);
        }
    }

    /**
     * Get job statistics
     */
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("total", jobs.size());
        stats.put("enabled", jobs.values().stream().filter(CronJob::isEnabled).count());
        stats.put("disabled", jobs.values().stream().filter(j -> !j.isEnabled()).count());
        stats.put("nextRun", jobs.values().stream()
                .filter(CronJob::isEnabled)
                .map(CronJob::getNextRun)
                .filter(Objects::nonNull)
                .min(Instant::compareTo)
                .orElse(null));

        int totalExecutions = jobs.values().stream()
                .mapToInt(CronJob::getExecutionCount)
                .sum();

        int failedJobs = (int) jobs.values().stream()
                .filter(j -> !j.isLastSuccess())
                .count();

        stats.put("totalExecutions", totalExecutions);
        stats.put("failedJobs", failedJobs);

        return stats;
    }

    @PreDestroy
    public void shutdown() {
        log.info("Shutting down Cron Service...");
        saveJobs();
    }
}
