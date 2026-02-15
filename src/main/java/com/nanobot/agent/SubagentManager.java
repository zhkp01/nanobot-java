package com.nanobot.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nanobot.bus.OutboundMessage;
import com.nanobot.config.NanobotProperties;
import com.nanobot.llm.ChatMessage;
import com.nanobot.llm.LLMProvider;
import com.nanobot.llm.LLMResponse;
import com.nanobot.session.Session;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages subagent execution
 * Allows parallel execution of multiple subagents for complex tasks
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SubagentManager {

    private final LLMProvider llmProvider;
    private final ContextBuilder contextBuilder;
    private final NanobotProperties properties;
    private final ObjectMapper objectMapper;

    private final Map<String, SubagentTask> activeTasks = new ConcurrentHashMap<>();

    /**
     * Execute a subagent with a specific goal
     */
    public Mono<SubagentResult> executeSubagent(Session session,
                                                 String goal,
                                                 SubagentConfig config) {
        String taskId = UUID.randomUUID().toString();

        return Mono.fromCallable(() -> {
            log.debug("Starting subagent task {}: {}", taskId, goal);

            SubagentTask task = SubagentTask.builder()
                    .taskId(taskId)
                    .goal(goal)
                    .config(config)
                    .startTime(System.currentTimeMillis())
                    .status("running")
                    .build();

            activeTasks.put(taskId, task);
            return task;
        })
                .flatMap(task -> runSubagent(session, task))
                .doFinally(signal -> activeTasks.remove(taskId))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Run a single subagent
     */
    private Mono<SubagentResult> runSubagent(Session session, SubagentTask task) {
        // Build subagent-specific context
        List<ChatMessage> context = buildSubagentContext(session, task.getGoal());

        // Execute the subagent
        return llmProvider.chat(context)
                .map(response -> SubagentResult.builder()
                        .taskId(task.getTaskId())
                        .goal(task.getGoal())
                        .result(response.getContent())
                        .success(response.isSuccess())
                        .durationMs(System.currentTimeMillis() - task.getStartTime())
                        .toolCalls(response.getToolCalls() != null ? response.getToolCalls().size() : 0)
                        .tokensUsed(response.getTokensUsed())
                        .build())
                .doOnSuccess(result -> {
                    task.setStatus("completed");
                    task.setResult(result);
                    log.debug("Subagent task {} completed in {}ms",
                            task.getTaskId(), result.getDurationMs());
                })
                .onErrorResume(e -> {
                    log.error("Subagent task {} failed: {}", task.getTaskId(), e.getMessage());
                    task.setStatus("failed");
                    SubagentResult errorResult = SubagentResult.builder()
                            .taskId(task.getTaskId())
                            .goal(task.getGoal())
                            .success(false)
                            .error(e.getMessage())
                            .durationMs(System.currentTimeMillis() - task.getStartTime())
                            .build();
                    task.setResult(errorResult);
                    return Mono.just(errorResult);
                });
    }

    /**
     * Execute multiple subagents in parallel
     */
    public Flux<SubagentResult> executeParallelSubagents(Session session,
                                                          List<String> goals,
                                                          SubagentConfig config) {
        log.debug("Starting {} parallel subagents", goals.size());

        return Flux.fromIterable(goals)
                .flatMap(goal -> executeSubagent(session, goal, config)
                        .onErrorResume(e -> Mono.just(SubagentResult.builder()
                                .goal(goal)
                                .success(false)
                                .error(e.getMessage())
                                .build())));
    }

    /**
     * Execute subagents in sequence
     */
    public Mono<List<SubagentResult>> executeSequentialSubagents(Session session,
                                                                    List<String> goals,
                                                                    SubagentConfig config) {
        log.debug("Starting {} sequential subagents", goals.size());

        List<SubagentResult> results = new ArrayList<>();

        return Flux.fromIterable(goals)
                .flatMap(goal -> executeSubagent(session, goal, config)
                        .doOnNext(results::add))
                .collectList()
                .map(ignored -> results);
    }

    /**
     * Execute a subagent tree (hierarchical subagents)
     */
    public Mono<SubagentResult> executeSubagentTree(Session session,
                                                    String rootGoal,
                                                    int maxDepth,
                                                    SubagentConfig config) {
        return executeSubagent(session, rootGoal, config)
                .flatMap(result -> {
                    if (maxDepth > 0 && result.isSuccess()) {
                        // Parse result for sub-goals
                        List<String> subGoals = extractSubGoals(result.getResult());
                        if (!subGoals.isEmpty()) {
                            return executeParallelSubagents(session, subGoals, config)
                                    .collectList()
                                    .map(childResults -> result.toBuilder()
                                            .children(childResults)
                                            .build());
                        }
                    }
                    return Mono.just(result);
                });
    }

    /**
     * Get active subagent tasks
     */
    public List<SubagentTask> getActiveTasks() {
        return new ArrayList<>(activeTasks.values());
    }

    /**
     * Cancel a subagent task
     */
    public Mono<Void> cancelTask(String taskId) {
        return Mono.fromRunnable(() -> {
            SubagentTask task = activeTasks.get(taskId);
            if (task != null) {
                task.setStatus("cancelled");
                log.info("Cancelled subagent task: {}", taskId);
            }
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    private List<ChatMessage> buildSubagentContext(Session session, String goal) {
        List<ChatMessage> context = new ArrayList<>();

        // Subagent system prompt
        context.add(ChatMessage.system(
            "You are a subagent with a specific task. " +
            "Focus on completing the assigned goal efficiently. " +
            "Provide a clear, concise result."
        ));

        // Add goal
        context.add(ChatMessage.system("Your task: " + goal));

        // Add relevant context from session
        List<ChatMessage> recentHistory = session.getRecentHistory(5);
        context.addAll(recentHistory);

        return context;
    }

    private List<String> extractSubGoals(String result) {
        // Simple extraction - look for patterns like "Sub-task: ..." or "Subgoal: ..."
        // In production, use the LLM to extract subgoals

        List<String> subGoals = new ArrayList<>();

        String[] lines = result.split("\n");
        for (String line : lines) {
            if (line.toLowerCase().contains("sub-task:") ||
                line.toLowerCase().contains("subgoal:") ||
                line.toLowerCase().contains("next step:")) {

                // Extract the actual goal text
                String goal = line.replaceAll("(?i)(sub-task:|subgoal:|next step:)", "").trim();
                if (!goal.isEmpty()) {
                    subGoals.add(goal);
                }
            }
        }

        return subGoals;
    }

    /**
     * Subagent configuration
     */
    @lombok.Data
    @lombok.Builder
    public static class SubagentConfig {
        private int maxTurns = 5;
        private int maxTokens = 1024;
        private double temperature = 0.5;
        private boolean enableTools = true;
        private Duration timeout = Duration.ofMinutes(5);
    }

    /**
     * Active subagent task
     */
    @lombok.Data
    @lombok.Builder
    public static class SubagentTask {
        private String taskId;
        private String goal;
        private SubagentConfig config;
        private long startTime;
        private String status;
        private SubagentResult result;
    }

    /**
     * Subagent execution result
     */
    @lombok.Data
    @lombok.Builder
    public static class SubagentResult {
        private String taskId;
        private String goal;
        private String result;
        private boolean success;
        private String error;
        private long durationMs;
        private int toolCalls;
        private int tokensUsed;
        private List<SubagentResult> children;
    }
}
