package com.nanobot.agent.tools;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * Base interface for all tools
 * Tools represent executable capabilities that the agent can use
 */
public interface Tool {

    /**
     * Get the unique name of this tool
     */
    String getName();

    /**
     * Get a description of what this tool does
     */
    String getDescription();

    /**
     * Get the JSON schema for tool parameters
     */
    String getParameters();

    /**
     * Validate parameters before execution
     * Returns empty list if valid, otherwise list of validation error messages
     */
    List<String> validateParams(Map<String, Object> parameters);

    /**
     * Execute the tool with the given parameters
     *
     * @param parameters Tool parameters
     * @return Mono containing the execution result
     */
    Mono<String> execute(Map<String, Object> parameters);

    /**
     * Check if this tool is enabled
     */
    default boolean isEnabled() {
        return true;
    }

    /**
     * Get the category of this tool (file, shell, web, message, cron, etc.)
     */
    default String getCategory() {
        return "general";
    }

    /**
     * Get the version of this tool
     */
    default String getVersion() {
        return "1.0.0";
    }

    /**
     * Tool parameter definition
     */
    @Data
    class Parameter {
        @JsonProperty("name")
        private String name;

        @JsonProperty("type")
        private String type;

        @JsonProperty("description")
        private String description;

        @JsonProperty("required")
        private boolean required;

        @JsonProperty("default")
        private Object defaultValue;

        @JsonProperty("enum")
        private List<String> enumValues;

        @JsonProperty("min")
        private Double min;

        @JsonProperty("max")
        private Double max;

        @JsonProperty("pattern")
        private String pattern;
    }
}
