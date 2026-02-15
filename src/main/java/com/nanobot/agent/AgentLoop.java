package com.nanobot.agent;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nanobot.bus.InboundMessage;
import com.nanobot.bus.MessageBus;
import com.nanobot.bus.OutboundMessage;
import com.nanobot.config.NanobotProperties;
import com.nanobot.llm.ChatMessage;
import com.nanobot.llm.LLMProvider;
import com.nanobot.llm.LLMResponse;
import com.nanobot.llm.LLMResponse.ToolCall;
import com.nanobot.session.Session;
import com.nanobot.session.SessionManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Core Agent processing loop
 * Handles inbound messages, coordinates with LLM and tools, produces outbound messages
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentLoop {

    private final MessageBus messageBus;
    private final LLMProvider llmProvider;
    private final SessionManager sessionManager;
    private final ContextBuilder contextBuilder;
    private final SubagentManager subagentManager;
    private final NanobotProperties properties;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @PostConstruct
    public void start() {
        log.info("Starting Agent Loop...");

        messageBus.inboundMessages()
                .flatMap(this::processMessage)
                .onErrorResume(e -> handleProcessingError(e))
                .subscribe();

        log.info("Agent Loop started - listening for inbound messages");
    }

    /**
     * Process an inbound message
     */
    private Mono<OutboundMessage> processMessage(InboundMessage inbound) {
        return Mono.fromCallable(() -> {
            log.info("Processing message from {}: {}", inbound.getSenderName(), inbound.getContent());

            // Get or create session
            String sessionId = getSessionId(inbound);
            Session session = sessionManager.getSession(sessionId);

            // Build context
            List<ChatMessage> context = contextBuilder.buildContext(session);

            // Add current user message
            context.add(ChatMessage.user(inbound.getContent()));

            // Limit context to max tokens
            int maxTokens = properties.getAgent().getMaxTokens();
            context = contextBuilder.limitContext(context, maxTokens);

            // Call LLM
            String model = properties.getLlm().getDefaultModel();
            double temperature = properties.getAgent().getTemperature();

            log.debug("Calling LLM with {} messages", context.size());
            LLMResponse response = llmProvider.chat(context, null, model, maxTokens, temperature)
                    .block();

            if (response == null || !response.isSuccess()) {
                throw new RuntimeException("LLM call failed: " +
                        (response != null ? response.getError() : "No response"));
            }

            // Handle tool calls if present
            if (response.hasToolCalls()) {
                return handleToolCalls(session, inbound, context, response);
            }

            // Save conversation to session
            session.addMessage(ChatMessage.user(inbound.getContent()));
            session.addMessage(ChatMessage.assistant(response.getContent()));

            // Build outbound message
            return OutboundMessage.reply(
                    inbound.getChannel(),
                    inbound.getChatId(),
                    response.getContent(),
                    inbound.getId()
            );

        }).subscribeOn(Schedulers.boundedElastic())
                .doOnNext(messageBus::publishOutbound)
                .doOnError(e -> log.error("Error processing message from {}",
                        inbound.getSenderName(), e));
    }

    /**
     * Handle tool calls from LLM response
     */
    private Mono<OutboundMessage> handleToolCalls(Session session,
                                                  InboundMessage inbound,
                                                  List<ChatMessage> context,
                                                  LLMResponse response) {
        return Mono.fromCallable(() -> {
            log.debug("Processing {} tool calls", response.getToolCalls().size());

            String assistantResponse = response.getContent() != null
                    ? response.getContent()
                    : "I'll help you with that using the available tools.";

            // Save initial assistant message
            session.addMessage(ChatMessage.user(inbound.getContent()));
            session.addMessage(ChatMessage.assistant(assistantResponse));

            // Execute tool calls
            List<String> toolResults = new ArrayList<>();
            for (ToolCall toolCall : response.getToolCalls()) {
                String toolResult = executeTool(toolCall);
                toolResults.add(toolNameAndResult(toolCall.getName(), toolResult));

                // Save tool execution to session
                session.addMessage(ChatMessage.tool(
                        toolCall.getName(),
                        toolResult
                ));

                // Build updated context with tool result
                context.add(ChatMessage.assistant(assistantResponse));
                context.add(ChatMessage.tool(toolCall.getName(), toolResult));
            }

            // Get final response from LLM
            LLMResponse finalResponse = llmProvider.chat(context).block();

            if (finalResponse == null || !finalResponse.isSuccess()) {
                throw new RuntimeException("LLM call after tool execution failed");
            }

            // Save final response
            session.addMessage(ChatMessage.assistant(finalResponse.getContent()));

            return OutboundMessage.reply(
                    inbound.getChannel(),
                    inbound.getChatId(),
                    finalResponse.getContent(),
                    inbound.getId()
            );

        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Execute a single tool call
     */
    private String executeTool(ToolCall toolCall) {
        try {
            // Parse tool arguments
            Map<String, Object> args = new HashMap<>();
            if (toolCall.getArguments() != null && !toolCall.getArguments().isEmpty()) {
                args = objectMapper.readValue(toolCall.getArguments(),
                        new TypeReference<>() {});
            }

            log.debug("Executing tool: {} with args: {}", toolCall.getName(), args);

            // Here we would delegate to ToolRegistry
            // For now, return a placeholder response
            return String.format("Tool %s executed with arguments: %s",
                    toolCall.getName(), args);

        } catch (Exception e) {
            log.error("Error executing tool {}: {}", toolCall.getName(), e.getMessage());
            return String.format("Error executing tool %s: %s",
                    toolCall.getName(), e.getMessage());
        }
    }

    private String toolNameAndResult(String toolName, String result) {
        return String.format("%s: %s", toolName, result);
    }

    /**
     * Generate a unique session ID from the inbound message
     */
    private String getSessionId(InboundMessage inbound) {
        return inbound.getChannel() + ":" + inbound.getChatId();
    }

    /**
     * Handle processing errors
     */
    private Mono<Void> handleProcessingError(Throwable e) {
        log.error("Error in agent loop: {}", e.getMessage(), e);
        return Mono.empty();
    }

    /**
     * Process a command (slash command, bot command, etc.)
     */
    public Mono<OutboundMessage> processCommand(InboundMessage inbound) {
        String command = inbound.getContent().trim();

        return Mono.fromCallable(() -> {
            return switch (command.toLowerCase()) {
                case "/help", "/start" -> OutboundMessage.reply(
                        inbound.getChannel(),
                        inbound.getChatId(),
                        getHelpMessage(),
                        inbound.getId()
                );
                case "/status" -> OutboundMessage.reply(
                        inbound.getChannel(),
                        inbound.getChatId(),
                        getStatusMessage(),
                        inbound.getId()
                );
                case "/clear" -> {
                    String sessionId = getSessionId(inbound);
                    sessionManager.getSession(sessionId).clear();
                    yield OutboundMessage.reply(
                            inbound.getChannel(),
                            inbound.getChatId(),
                            "Conversation cleared.",
                            inbound.getId()
                    );
                }
                default -> OutboundMessage.reply(
                        inbound.getChannel(),
                        inbound.getChatId(),
                        "Unknown command. Type /help for available commands.",
                        inbound.getId()
                );
            };
        }).subscribeOn(Schedulers.boundedElastic());
    }

    private String getHelpMessage() {
        return """
                *Available Commands:*
                /help - Show this help message
                /status - Show agent status
                /clear - Clear conversation history

                Just chat with me normally and I'll use my tools to help you!
                """;
    }

    private String getStatusMessage() {
        var stats = messageBus.getStats();
        return String.format("""
                *Agent Status*
                Inbound messages: %d
                Outbound messages: %d
                Errors: %d
                Active sessions: %d
                """,
                stats.inboundCount(),
                stats.outboundCount(),
                stats.errorCount(),
                sessionManager.getActiveSessionCount()
        );
    }
}
