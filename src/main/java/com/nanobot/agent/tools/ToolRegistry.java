package com.nanobot.agent.tools;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nanobot.config.NanobotProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Tool Registry - manages all available tools
 * Handles tool discovery, registration, validation, and execution
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ToolRegistry {

    private final List<Tool> tools;
    private final NanobotProperties properties;
    private final ObjectMapper objectMapper;

    private final Map<String, Tool> toolMap = new ConcurrentHashMap<>();
    private final Map<String, List<Tool>> categoryMap = new ConcurrentHashMap<>();

    @PostConstruct
    public void registerDefaultTools() {
        log.info("Registering tools...");

        for (Tool tool : tools) {
            registerTool(tool);
        }

        log.info("Registered {} tools across {} categories",
                toolMap.size(), categoryMap.size());
        log.info("Available tools: {}", toolMap.keySet());
    }

    /**
     * Register a new tool
     */
    public void registerTool(Tool tool) {
        String name = tool.getName();

        if (toolMap.containsKey(name)) {
            log.warn("Tool '{}' already registered, skipping duplicate", name);
            return;
        }

        if (!tool.isEnabled()) {
            log.debug("Tool '{}' is disabled, skipping registration", name);
            return;
        }

        // Check if tool category is enabled in configuration
        if (!isToolCategoryEnabled(tool.getCategory())) {
            log.debug("Tool category '{}' is disabled, skipping tool '{}'",
                    tool.getCategory(), name);
            return;
        }

        toolMap.put(name, tool);

        // Add to category map
        categoryMap.computeIfAbsent(tool.getCategory(), k -> new ArrayList<>())
                .add(tool);

        log.debug("Registered tool: {} (category: {}, version: {})",
                name, tool.getCategory(), tool.getVersion());
    }

    /**
     * Unregister a tool
     */
    public void unregisterTool(String name) {
        Tool tool = toolMap.remove(name);
        if (tool != null) {
            categoryMap.getOrDefault(tool.getCategory(), Collections.emptyList())
                    .remove(tool);
            log.info("Unregistered tool: {}", name);
        }
    }

    /**
     * Get a tool by name
     */
    public Optional<Tool> getTool(String name) {
        return Optional.ofNullable(toolMap.get(name));
    }

    /**
     * Get all registered tools
     */
    public List<Tool> getAllTools() {
        return new ArrayList<>(toolMap.values());
    }

    /**
     * Get tools by category
     */
    public List<Tool> getToolsByCategory(String category) {
        return categoryMap.getOrDefault(category, Collections.emptyList());
    }

    /**
     * Get tool categories
     */
    public Set<String> getCategories() {
        return categoryMap.keySet();
    }

    /**
     * Execute a tool by name
     */
    public reactor.core.publisher.Mono<String> execute(String name, Map<String, Object> parameters) {
        return Mono.fromCallable(() -> {
            Tool tool = toolMap.get(name);
            if (tool == null) {
                throw new IllegalArgumentException("Tool not found: " + name);
            }

            // Validate parameters
            List<String> validationErrors = tool.validateParams(parameters);
            if (!validationErrors.isEmpty()) {
                String errorMsg = "Validation errors: " + String.join(", ", validationErrors);
                throw new IllegalArgumentException(errorMsg);
            }

            return tool.execute(parameters).block();
        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic());
    }

    /**
     * Validate tool parameters
     */
    public List<String> validateParams(String name, Map<String, Object> parameters) {
        Tool tool = toolMap.get(name);
        if (tool == null) {
            return List.of("Tool not found: " + name);
        }
        return tool.validateParams(parameters);
    }

    /**
     * Get tools specification for LLM (in LangChain4j format)
     */
    public String getToolSpecifications() {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("# Available Tools\n\n");

            for (Tool tool : toolMap.values()) {
                sb.append(String.format("## %s\n", tool.getName()));
                sb.append(String.format("**Description:** %s\n\n", tool.getDescription()));
                sb.append(String.format("**Parameters:**\n```json\n%s\n```\n\n", tool.getParameters()));
            }

            return sb.toString();
        } catch (Exception e) {
            log.error("Failed to generate tool specifications", e);
            return "";
        }
    }

    /**
     * Get tool descriptions for LLM (simple format)
     */
    public String getToolDescriptions() {
        return toolMap.values().stream()
                .map(tool -> String.format("- %s: %s", tool.getName(), tool.getDescription()))
                .collect(Collectors.joining("\n"));
    }

    /**
     * Get tools as JSON array
     */
    public String getToolsAsJson() {
        try {
            return objectMapper.writeValueAsString(
                    toolMap.values().stream()
                            .map(this::toolToJsonMap)
                            .toList()
            );
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize tools to JSON", e);
            return "[]";
        }
    }

    /**
     * Search tools by name or description
     */
    public List<Tool> searchTools(String query) {
        String lowerQuery = query.toLowerCase();
        return toolMap.values().stream()
                .filter(tool -> tool.getName().toLowerCase().contains(lowerQuery) ||
                        tool.getDescription().toLowerCase().contains(lowerQuery))
                .toList();
    }

    private Map<String, Object> toolToJsonMap(Tool tool) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", tool.getName());
        map.put("description", tool.getDescription());
        map.put("parameters", tool.getParameters());
        map.put("category", tool.getCategory());
        map.put("version", tool.getVersion());
        return map;
    }

    private boolean isToolCategoryEnabled(String category) {
        return switch (category) {
            case "file" -> properties.getTools().isFileEnabled();
            case "shell" -> properties.getTools().isShellEnabled();
            case "web" -> properties.getTools().isWebEnabled();
            case "message" -> properties.getTools().isMessageEnabled();
            case "cron" -> properties.getTools().isCronEnabled();
            default -> true;
        };
    }
}
