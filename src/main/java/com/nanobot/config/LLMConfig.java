package com.nanobot.config;

import dev.langchain4j.model.anthropic.AnthropicChatModel;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.time.Duration;

/**
 * LLM Provider Configuration
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties(NanobotProperties.class)
public class LLMConfig {

    private final NanobotProperties properties;

    @Bean
    @Primary
    public ChatLanguageModel chatLanguageModel() {
        String provider = properties.getLlm().getDefaultProvider();
        String model = properties.getLlm().getDefaultModel();
        String apiKey = properties.getLlm().getApiKey();
        String baseUrl = properties.getLlm().getBaseUrl();
        int timeout = properties.getLlm().getTimeout();
        double temperature = properties.getAgent().getTemperature();
        int maxTokens = properties.getAgent().getMaxTokens();

        log.info("Initializing LLM provider: {}, model: {}", provider, model);

        return switch (provider.toLowerCase()) {
            case "openai", "deepseek", "openrouter" -> {
                OpenAiChatModel.Builder builder = OpenAiChatModel.builder()
                        .apiKey(apiKey)
                        .modelName(model)
                        .temperature(temperature)
                        .maxTokens(maxTokens)
                        .timeout(Duration.ofSeconds(timeout));

                if (baseUrl != null && !baseUrl.isEmpty()) {
                    builder.baseUrl(baseUrl);
                }

                yield builder.build();
            }
            case "anthropic", "claude" -> AnthropicChatModel.builder()
                    .apiKey(apiKey)
                    .modelName(model)
                    .temperature(temperature)
                    .maxTokens(maxTokens)
                    .timeout(Duration.ofSeconds(timeout))
                    .build();
            default -> throw new IllegalArgumentException("Unsupported LLM provider: " + provider);
        };
    }
}
