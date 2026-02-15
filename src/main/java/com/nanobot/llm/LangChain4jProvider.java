package com.nanobot.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.openai.OpenAiChatModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/**
 * LLM Provider implementation using LangChain4j
 */
@Slf4j
@Component
public class LangChain4jProvider implements LLMProvider {

    private final ChatLanguageModel chatModel;
    private final ObjectMapper objectMapper;

    private final String providerName;
    private final String defaultModel;

    public LangChain4jProvider(ChatLanguageModel chatModel,
                              String providerName,
                              String defaultModel,
                              ObjectMapper objectMapper) {
        this.chatModel = chatModel;
        this.providerName = providerName;
        this.defaultModel = defaultModel;
        this.objectMapper = objectMapper;
    }

    @Override
    public String getName() {
        return providerName;
    }

    @Override
    public String getDefaultModel() {
        return defaultModel;
    }

    @Override
    public boolean isAvailable() {
        try {
            // Simple availability check by making a minimal request
            String result = chatModel.generate("Hi");
            return result != null;
        } catch (Exception e) {
            log.warn("LLM provider '{}' is not available: {}", providerName, e.getMessage());
            return false;
        }
    }

    @Override
    public Mono<LLMResponse> chat(List<ChatMessage> messages,
                                   List<ToolSpecification> tools,
                                   String model,
                                   int maxTokens,
                                   double temperature) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();

            // Convert ChatMessage to LangChain4j's dev.langchain4j.data.message.ChatMessage
            List<dev.langchain4j.data.message.ChatMessage> langChainMessages = messages.stream()
                    .map(this::convertToLangChainMessage)
                    .toList();

            ChatResponse response;

            if (tools != null && !tools.isEmpty()) {
                // With tool calling
                response = chatModel.generate(langChainMessages, tools);
            } else {
                // Regular chat
                response = chatModel.generate(langChainMessages);
            }

            long duration = System.currentTimeMillis() - startTime;

            return buildLLMResponse(response, duration, model);
        }).subscribeOn(Schedulers.boundedElastic())
                .onErrorResume(e -> {
                    log.error("Error calling LLM: {}", e.getMessage(), e);
                    return Mono.just(LLMResponse.error(e.getMessage(), providerName));
                });
    }

    @Override
    public Mono<String> streamChat(List<ChatMessage> messages,
                                   List<ToolSpecification> tools,
                                   String model,
                                   int maxTokens,
                                   double temperature) {
        return Mono.fromCallable(() -> {
            List<dev.langchain4j.data.message.ChatMessage> langChainMessages = messages.stream()
                    .map(this::convertToLangChainMessage)
                    .toList();

            StringBuilder sb = new StringBuilder();

            if (tools != null && !tools.isEmpty()) {
                chatModel.generate(langChainMessages, tools)
                        .content()
                        .stream()
                        .forEach(sb::append);
            } else {
                chatModel.generate(langChainMessages)
                        .content()
                        .stream()
                        .forEach(sb::append);
            }

            return sb.toString();
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public int countTokens(String text) {
        try {
            // LangChain4j doesn't have a simple token count API
            // Using a rough estimation (4 characters per token)
            return (int) Math.ceil(text.length() / 4.0);
        } catch (Exception e) {
            log.warn("Failed to count tokens: {}", e.getMessage());
            return text.length();
        }
    }

    @Override
    public List<String> getAvailableModels() {
        // This would typically be retrieved from the provider API
        // For now, return common models
        return switch (providerName.toLowerCase()) {
            case "openai" -> List.of("gpt-4", "gpt-4-turbo", "gpt-3.5-turbo");
            case "anthropic", "claude" -> List.of("claude-3-opus", "claude-3-sonnet", "claude-3-haiku");
            case "deepseek" -> List.of("deepseek-chat", "deepseek-coder");
            default -> List.of(defaultModel);
        };
    }

    private dev.langchain4j.data.message.ChatMessage convertToLangChainMessage(ChatMessage msg) {
        return switch (msg.getRole()) {
            case SYSTEM -> dev.langchain4j.data.message.SystemMessage.from(msg.getContent());
            case USER -> dev.langchain4j.data.message.UserMessage.from(msg.getContent());
            case ASSISTANT -> dev.langchain4j.data.message.AiMessage.from(msg.getContent());
            case TOOL -> dev.langchain4j.data.message.ToolExecutionResultMessage.from(
                    msg.getToolName(),
                    msg.getToolResult()
            );
        };
    }

    private LLMResponse buildLLMResponse(ChatResponse response, long durationMs, String model) {
        LLMResponse.LLMResponseBuilder builder = LLMResponse.builder()
                .provider(providerName)
                .model(model)
                .duration(Duration.ofMillis(durationMs))
                .finishReason(response.finishReason() != null ? response.finishReason().name() : "unknown");

        // Extract content
        if (response.content() != null) {
            builder.content(response.content());
        }

        // Extract token usage
        if (response.tokenUsage() != null) {
            builder.promptTokens(response.tokenUsage().inputTokenCount());
            builder.completionTokens(response.tokenUsage().outputTokenCount());
            builder.tokensUsed(response.tokenUsage().totalTokenCount());
        }

        // Extract tool calls if present
        if (response.aiMessage() != null && response.aiMessage().hasToolExecutionRequests()) {
            List<LLMResponse.ToolCall> toolCalls = response.aiMessage().toolExecutionRequests().stream()
                    .map(req -> LLMResponse.ToolCall.builder()
                            .id(req.id())
                            .name(req.name())
                            .arguments(req.arguments())
                            .build())
                    .collect(Collectors.toList());
            builder.toolCalls(toolCalls);
        }

        return builder.build();
    }
}
