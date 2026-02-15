package com.nanobot.agent.tools;

import com.nanobot.cron.CronJob;
import com.nanobot.cron.CronService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Cron operations tool
 * Allows the agent to manage scheduled tasks
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CronTool implements Tool {

    private final CronService cronService;

    @Override
    public String getName() {
        return "cron";
    }

    @Override
    public String getDescription() {
        return "Create, list, and manage scheduled cron jobs";
    }

    @Override
    public String getParameters() {
        return """
                {
                  "type": "object",
                  "properties": {
                    "action": {
                      "type": "string",
                      "enum": ["create", "list", "delete", "pause", "resume"],
                      "description": "The cron operation to perform"
                    },
                    "job_id": {
                      "type": "string",
                      "description": "Job ID (for delete/pause/resume actions)"
                    },
                    "name": {
                      "type": "string",
                      "description": "Job name (for create action)"
                    },
                    "command": {
                      "type": "string",
                      "description": "Command or action to execute (for create action)"
                    },
                    "schedule": {
                      "type": "string",
                      "description": "Cron expression (e.g., '0 * * * *' for hourly)"
                    },
                    "channel": {
                      "type": "string",
                      "description": "Channel to send results to (optional)"
                    },
                    "chat_id": {
                      "type": "string",
                      "description": "Chat ID to send results to (optional)"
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

        if ("create".equals(action)) {
            if (parameters.get("command") == null) {
                errors.add("command is required for create action");
            }
            if (parameters.get("schedule") == null) {
                errors.add("schedule is required for create action");
            }
        }

        if ("delete".equals(action) || "pause".equals(action) || "resume".equals(action)) {
            if (parameters.get("job_id") == null) {
                errors.add("job_id is required for " + action + " action");
            }
        }

        return errors;
    }

    @Override
    public reactor.core.publisher.Mono<String> execute(Map<String, Object> parameters) {
        return reactor.core.publisher.Mono.fromCallable(() -> {
            String action = (String) parameters.get("action");

            return switch (action.toLowerCase()) {
                case "create" -> createJob(parameters);
                case "list" -> listJobs();
                case "delete" -> deleteJob(parameters);
                case "pause" -> pauseJob(parameters);
                case "resume" -> resumeJob(parameters);
                default -> "Error: Unknown action: " + action;
            };

        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .doOnError(e -> log.error("CronTool error: {}", e.getMessage()));
    }

    @Override
    public String getCategory() {
        return "cron";
    }

    private String createJob(Map<String, Object> parameters) {
        String name = (String) parameters.get("name");
        String command = (String) parameters.get("command");
        String schedule = (String) parameters.get("schedule");
        String channel = (String) parameters.get("channel");
        String chatId = (String) parameters.get("chat_id");

        CronJob job = CronJob.builder()
                .id(java.util.UUID.randomUUID().toString())
                .name(name != null ? name : command)
                .command(command)
                .schedule(schedule)
                .channel(channel)
                .chatId(chatId)
                .enabled(true)
                .build();

        cronService.addJob(job);

        log.info("Created cron job: {} with schedule: {}", job.getName(), schedule);
        return String.format("Created cron job '%s' (ID: %s) with schedule: %s",
                job.getName(), job.getId(), schedule);
    }

    private String listJobs() {
        List<CronJob> jobs = cronService.getAllJobs();

        if (jobs.isEmpty()) {
            return "No cron jobs scheduled.";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Scheduled Cron Jobs:\n\n");

        for (CronJob job : jobs) {
            sb.append(String.format("- %s (ID: %s)\n", job.getName(), job.getId()));
            sb.append(String.format("  Schedule: %s\n", job.getSchedule()));
            sb.append(String.format("  Command: %s\n", job.getCommand()));
            sb.append(String.format("  Status: %s\n", job.isEnabled() ? "Active" : "Paused"));
            sb.append(String.format("  Last run: %s\n",
                    job.getLastRun() != null ? job.getLastRun() : "Never"));
            sb.append("\n");
        }

        return sb.toString();
    }

    private String deleteJob(Map<String, Object> parameters) {
        String jobId = (String) parameters.get("job_id");

        if (cronService.removeJob(jobId)) {
            log.info("Deleted cron job: {}", jobId);
            return "Deleted cron job: " + jobId;
        } else {
            return "Error: Job not found: " + jobId;
        }
    }

    private String pauseJob(Map<String, Object> parameters) {
        String jobId = (String) parameters.get("job_id");

        if (cronService.pauseJob(jobId)) {
            log.info("Paused cron job: {}", jobId);
            return "Paused cron job: " + jobId;
        } else {
            return "Error: Job not found: " + jobId;
        }
    }

    private String resumeJob(Map<String, Object> parameters) {
        String jobId = (String) parameters.get("job_id");

        if (cronService.resumeJob(jobId)) {
            log.info("Resumed cron job: {}", jobId);
            return "Resumed cron job: " + jobId;
        } else {
            return "Error: Job not found: " + jobId;
        }
    }
}
