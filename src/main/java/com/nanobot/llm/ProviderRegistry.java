package com.nanobot.llm;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Registry for LLM providers
 * Manages multiple LLM providers and handles provider selection
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProviderRegistry {

    private final List<LLMProvider> providers;
    private final Map<String, LLMProvider> providerMap = new ConcurrentHashMap<>();

    private String defaultProvider;
    private String defaultModel;

    @PostConstruct
    public void initialize() {
        log.info("Initializing LLM Provider Registry...");

        for (LLMProvider provider : providers) {
            String name = provider.getName();
            providerMap.put(name, provider);

            if (defaultProvider == null) {
                defaultProvider = name;
                defaultModel = provider.getDefaultModel();
            }

            log.info("Registered LLM provider: {} (model: {})", name, provider.getDefaultModel());
        }

        if (providers.isEmpty()) {
            log.warn("No LLM providers configured!");
        } else {
            log.info("Default LLM provider: {} (model: {})", defaultProvider, defaultModel);
        }
    }

    /**
     * Get a provider by name
     */
    public Optional<LLMProvider> getProvider(String name) {
        return Optional.ofNullable(providerMap.get(name));
    }

    /**
     * Get the default provider
     */
    public LLMProvider getDefaultProvider() {
        if (defaultProvider == null || !providerMap.containsKey(defaultProvider)) {
            throw new IllegalStateException("No default LLM provider available");
        }
        return providerMap.get(defaultProvider);
    }

    /**
     * Get all available providers
     */
    public List<LLMProvider> getAllProviders() {
        return List.copyOf(providers);
    }

    /**
     * Get only available providers (those with valid API keys)
     */
    public List<LLMProvider> getAvailableProviders() {
        return providers.stream()
                .filter(LLMProvider::isAvailable)
                .collect(Collectors.toList());
    }

    /**
     * Set the default provider
     */
    public void setDefaultProvider(String name) {
        if (!providerMap.containsKey(name)) {
            throw new IllegalArgumentException("Unknown provider: " + name);
        }
        defaultProvider = name;
        defaultModel = providerMap.get(name).getDefaultModel();
        log.info("Default LLM provider set to: {}", name);
    }

    /**
     * Set the default model
     */
    public void setDefaultModel(String model) {
        defaultModel = model;
        log.info("Default model set to: {}", model);
    }

    /**
     * Get the default model name
     */
    public String getDefaultModel() {
        return defaultModel;
    }

    /**
     * Get all available models from all providers
     */
    public Map<String, List<String>> getAllAvailableModels() {
        return providers.stream()
                .collect(Collectors.toMap(
                        LLMProvider::getName,
                        LLMProvider::getAvailableModels
                ));
    }

    /**
     * Get models for a specific provider
     */
    public List<String> getAvailableModels(String providerName) {
        return getProvider(providerName)
                .map(LLMProvider::getAvailableModels)
                .orElse(List.of());
    }

    /**
     * Check if a provider is available
     */
    public boolean isProviderAvailable(String name) {
        return getProvider(name)
                .map(LLMProvider::isAvailable)
                .orElse(false);
    }

    /**
     * Get provider status
     */
    public String getStatus() {
        StringBuilder sb = new StringBuilder();
        sb.append("LLM Provider Status:\n");
        for (LLMProvider provider : providers) {
            boolean available = provider.isAvailable();
            boolean isDefault = provider.getName().equals(defaultProvider);
            sb.append(String.format("  %s%s: %s\n",
                    provider.getName(),
                    isDefault ? " (default)" : "",
                    available ? "✓ Available" : "✗ Unavailable"
            ));
        }
        return sb.toString();
    }
}
