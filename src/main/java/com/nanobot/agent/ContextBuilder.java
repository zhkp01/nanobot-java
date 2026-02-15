package com.nanobot.agent;

import com.nanobot.config.NanobotProperties;
import com.nanobot.llm.ChatMessage;
import com.nanobot.llm.LLMProvider.ChatRole;
import com.nanobot.session.Session;
import com.nanobot.session.MemoryStore;
import com.nanobot.skills.Skill;
import com.nanobot.skills.SkillLoader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the context for LLM interactions
 * Combines system prompt, memory, session history, and skills
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ContextBuilder {

    private final NanobotProperties properties;
    private final MemoryStore memoryStore;
    private final SkillLoader skillLoader;

    /**
     * Build the full context for a new conversation
     */
    public List<ChatMessage> buildContext(Session session) {
        List<ChatMessage> context = new ArrayList<>();

        // System prompt
        context.add(ChatMessage.system(buildSystemPrompt()));

        // Memory (if enabled)
        if (properties.getAgent().isMemoryEnabled()) {
            String memory = memoryStore.getMemory(session.getSessionId());
            if (memory != null && !memory.isEmpty()) {
                context.add(ChatMessage.system(
                    "Relevant memory:\n" + memory
                ));
            }
        }

        // Skills (if enabled)
        if (properties.getAgent().isSkillsEnabled()) {
            String skillsInfo = buildSkillsInfo();
            if (!skillsInfo.isEmpty()) {
                context.add(ChatMessage.system(skillsInfo));
            }
        }

        // Session history
        List<ChatMessage> history = session.getHistory();
        context.addAll(history);

        return context;
    }

    /**
     * Build the system prompt
     */
    private String buildSystemPrompt() {
        StringBuilder prompt = new StringBuilder();

        // Base system prompt
        prompt.append(properties.getAgent().getSystemPrompt());
        prompt.append("\n\n");

        // Add capabilities
        prompt.append("You are an AI assistant with access to various tools. ");
        prompt.append("Use tools when appropriate to help with tasks.\n");

        // Add constraints
        prompt.append("\nConstraints:\n");
        prompt.append("- Be helpful and accurate\n");
        prompt.append("- If you don't know something, say so\n");
        prompt.append("- Ask for clarification if needed\n");
        prompt.append("- Use tools responsibly\n");
        prompt.append("- Keep responses concise unless asked otherwise\n");

        return prompt.toString();
    }

    /**
     * Build skills information
     */
    private String buildSkillsInfo() {
        List<Skill> skills = skillLoader.getLoadedSkills();
        if (skills.isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Available Skills:\n");

        for (Skill skill : skills) {
            sb.append(String.format("- %s: %s\n",
                skill.getName(),
                skill.getDescription()
            ));
        }

        sb.append("\n");
        return sb.toString();
    }

    /**
     * Build context with additional information
     */
    public List<ChatMessage> buildContext(Session session, String additionalContext) {
        List<ChatMessage> context = buildContext(session);

        if (additionalContext != null && !additionalContext.isEmpty()) {
            context.add(ChatMessage.system(
                "Additional Context:\n" + additionalContext
            ));
        }

        return context;
    }

    /**
     * Build context for a tool call response
     */
    public List<ChatMessage> buildToolCallContext(Session session,
                                                  ChatMessage previousUserMessage,
                                                  String toolName,
                                                  String toolResult) {
        List<ChatMessage> context = new ArrayList<>();

        // System prompt
        context.add(ChatMessage.system(buildSystemPrompt()));

        // Relevant memory
        if (properties.getAgent().isMemoryEnabled()) {
            String memory = memoryStore.getMemory(session.getSessionId());
            if (memory != null && !memory.isEmpty()) {
                context.add(ChatMessage.system("Relevant memory:\n" + memory));
            }
        }

        // Session history
        context.addAll(session.getHistory());

        // Previous user message
        context.add(previousUserMessage);

        // Tool result
        context.add(ChatMessage.tool(toolName, toolResult));

        return context;
    }

    /**
     * Limit context to maximum tokens
     */
    public List<ChatMessage> limitContext(List<ChatMessage> context, int maxTokens) {
        // Simple implementation - remove oldest messages if too long
        // In production, use proper token counting

        int estimatedTokens = context.stream()
                .mapToInt(msg -> msg.getContent() != null ? msg.getContent().length() / 4 : 0)
                .sum();

        if (estimatedTokens <= maxTokens) {
            return context;
        }

        // Always keep system message, then remove oldest non-system messages
        List<ChatMessage> limited = new ArrayList<>();
        int tokens = 0;

        for (ChatMessage msg : context) {
            int msgTokens = msg.getContent() != null ? msg.getContent().length() / 4 : 0;

            if (msg.getRole() == ChatRole.SYSTEM || tokens + msgTokens <= maxTokens) {
                limited.add(msg);
                tokens += msgTokens;
            }
        }

        log.debug("Context reduced from {} to {} messages, estimated tokens: {} -> {}",
                context.size(), limited.size(), estimatedTokens, tokens);

        return limited;
    }
}
