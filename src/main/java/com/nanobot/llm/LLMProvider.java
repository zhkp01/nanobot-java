package com.nanobot.llm;

import dev.langchain4j.agent.tool.ToolSpecification;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * Interface for LLM providers
 * Abstracts different LLM APIs (OpenAI, Anthropic, etc.)
 */
public interface LLMProvider {

    /**
     * Get the provider name (openai, anthropic, mistral, deepseek, etc.)
     */
    String getName();

    /**
     * Get the default model for this provider
     */
    String getDefaultModel();

    /**
     * Check if this provider is available (has valid API key)
     */
    boolean isAvailable();

    /**
     * Send a chat request to the LLM
     *
     * @param messages List of chat messages
     * @param tools Optional tool specifications for function calling
     * @param model Model name
     * @param maxTokens Maximum tokens to generate
     * @param temperature Temperature (0.0 - 2.0)
     * @return Mono containing the LLM response
     */
    Mono<LLMResponse> chat(List<ChatMessage> messages,
                           List<ToolSpecification> tools,
                           String model,
                           int maxTokens,
                           double temperature);

    /**
     * Send a simple chat request with default settings
     */
    default Mono<LLMResponse> chat(List<ChatMessage> messages) {
        return chat(messages, null, getDefaultModel(), 2048, 0.7);
    }

    /**
     * Send a simple text chat request
     */
    default Mono<LLMResponse> chat(String userMessage) {
        return chat(List.of(new ChatMessage(ChatRole.USER, userMessage)));
    }

    /**
     * Stream a chat response
     */
    Mono<String> streamChat(List<ChatMessage> messages,
                           List<ToolSpecification> tools,
                           String model,
                           int maxTokens,
                           double temperature);

    /**
     * Count tokens in a text
     */
    int countTokens(String text);

    /**
     * Get available models for this provider
     */
    List<String> getAvailableModels();

    /**
     * Chat message role
     */
    enum ChatRole {
        SYSTEM,
        USER,
        ASSISTANT,
        TOOL
    }
}
