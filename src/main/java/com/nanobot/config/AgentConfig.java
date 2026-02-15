package com.nanobot.config;

import com.nanobot.agent.tools.Tool;
import com.nanobot.llm.LLMProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Agent configuration
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties(NanobotProperties.class)
public class AgentConfig {

    private final NanobotProperties properties;
    private final List<Tool> tools;
    private final List<LLMProvider> llmProviders;

    @Bean
    public String agentSystemPrompt() {
        return properties.getAgent().getSystemPrompt();
    }

    @Bean
    public int agentMaxTurns() {
        return properties.getAgent().getMaxTurns();
    }

    @Bean
    public int agentMaxTokens() {
        return properties.getAgent().getMaxTokens();
    }

    @Bean
    public double agentTemperature() {
        return properties.getAgent().getTemperature();
    }

    @Bean
    public boolean agentMemoryEnabled() {
        return properties.getAgent().isMemoryEnabled();
    }

    @Bean
    public boolean agentSkillsEnabled() {
        return properties.getAgent().isSkillsEnabled();
    }
}
