package com.nanobot.skills;

import com.nanobot.bus.OutboundMessage;
import com.nanobot.session.Session;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * Interface for skills
 * Skills are modular capabilities that can be loaded dynamically
 */
public interface Skill {

    /**
     * Get the unique name of this skill
     */
    String getName();

    /**
     * Get a description of what this skill does
     */
    String getDescription();

    /**
     * Get the version of this skill
     */
    String getVersion();

    /**
     * Get the author of this skill
     */
    String getAuthor();

    /**
     * Check if this skill is enabled
     */
    boolean isEnabled();

    /**
     * Execute the skill
     *
     * @param session The current session
     * @param message The inbound message that triggered the skill
     * @param parameters Skill parameters
     * @return Mono containing outbound message(s)
     */
    Mono<OutboundMessage> execute(Session session,
                                  com.nanobot.bus.InboundMessage message,
                                  Map<String, Object> parameters);

    /**
     * Get the trigger pattern for this skill
     * Returns null if skill is not triggered by pattern matching
     */
    String getTriggerPattern();

    /**
     * Check if this skill should handle the given message
     */
    default boolean shouldHandle(com.nanobot.bus.InboundMessage message) {
        if (!isEnabled()) {
            return false;
        }

        String pattern = getTriggerPattern();
        if (pattern == null || pattern.isEmpty()) {
            return false;
        }

        return message.getContent().toLowerCase().contains(pattern.toLowerCase());
    }

    /**
     * Get skill metadata
     */
    default Map<String, Object> getMetadata() {
        return Map.of();
    }

    /**
     * Get skill requirements (tools, permissions, etc.)
     */
    default SkillRequirements getRequirements() {
        return new SkillRequirements();
    }

    /**
     * Skill requirements
     */
    record SkillRequirements(
            java.util.Set<String> requiredTools,
            java.util.Set<String> requiredPermissions,
            boolean requiresFileAccess,
            boolean requiresShellAccess,
            boolean requiresWebAccess
    ) {
        public SkillRequirements() {
            this(
                    java.util.Set.of(),
                    java.util.Set.of(),
                    false,
                    false,
                    false
            );
        }
    }

    /**
     * Skill result
     */
    record SkillResult(
            boolean success,
            String message,
            Map<String, Object> data
    ) {
        public static SkillResult success(String message) {
            return new SkillResult(true, message, Map.of());
        }

        public static SkillResult error(String message) {
            return new SkillResult(false, message, Map.of());
        }
    }
}
