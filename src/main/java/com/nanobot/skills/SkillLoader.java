package com.nanobot.skills;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nanobot.config.NanobotProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Loads and manages skills
 * Skills can be loaded from a skills directory
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SkillLoader {

    private final NanobotProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final List<Skill> loadedSkills = new ArrayList<>();
    private final Map<String, SkillDefinition> skillDefinitions = new HashMap<>();

    private Path skillsDir;

    @PostConstruct
    public void initialize() {
        log.info("Initializing Skill Loader...");

        skillsDir = Paths.get(properties.getAgent().getSkillsDir()).toAbsolutePath();

        try {
            // Create skills directory if it doesn't exist
            if (!Files.exists(skillsDir)) {
                Files.createDirectories(skillsDir);
                createExampleSkills();
            }

            // Load skill definitions
            loadSkillDefinitions();

            log.info("Skill Loader initialized with {} skills", loadedSkills.size());

        } catch (IOException e) {
            log.error("Failed to initialize Skill Loader", e);
        }
    }

    /**
     * Load all skill definitions from the skills directory
     */
    private void loadSkillDefinitions() {
        if (!Files.exists(skillsDir)) {
            log.warn("Skills directory does not exist: {}", skillsDir);
            return;
        }

        try (Stream<Path> paths = Files.walk(skillsDir)) {
            List<Path> skillFiles = paths
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".json"))
                    .toList();

            for (Path skillFile : skillFiles) {
                loadSkillDefinition(skillFile);
            }

        } catch (IOException e) {
            log.error("Failed to load skill definitions", e);
        }
    }

    /**
     * Load a skill definition from a JSON file
     */
    private void loadSkillDefinition(Path skillFile) {
        try {
            String json = Files.readString(skillFile);
            SkillDefinition definition = objectMapper.readValue(json, SkillDefinition.class);

            skillDefinitions.put(definition.getName(), definition);

            // Create a simple skill instance from the definition
            SimpleSkill skill = new SimpleSkill(definition);
            loadedSkills.add(skill);

            log.info("Loaded skill: {} (v{}) by {}",
                    definition.getName(),
                    definition.getVersion(),
                    definition.getAuthor());

        } catch (IOException e) {
            log.error("Failed to load skill definition from: {}", skillFile, e);
        }
    }

    /**
     * Reload all skills
     */
    public void reloadSkills() {
        log.info("Reloading skills...");

        loadedSkills.clear();
        skillDefinitions.clear();

        loadSkillDefinitions();

        log.info("Reloaded {} skills", loadedSkills.size());
    }

    /**
     * Get all loaded skills
     */
    public List<Skill> getLoadedSkills() {
        return List.copyOf(loadedSkills);
    }

    /**
     * Get a skill by name
     */
    public Optional<Skill> getSkill(String name) {
        return loadedSkills.stream()
                .filter(skill -> name.equals(skill.getName()))
                .findFirst();
    }

    /**
     * Get skills that match a trigger pattern
     */
    public List<Skill> getSkillsForPattern(String pattern) {
        return loadedSkills.stream()
                .filter(skill -> {
                    String skillPattern = skill.getTriggerPattern();
                    return skillPattern != null && pattern.toLowerCase().contains(skillPattern.toLowerCase());
                })
                .collect(Collectors.toList());
    }

    /**
     * Get skill definition
     */
    public Optional<SkillDefinition> getSkillDefinition(String name) {
        return Optional.ofNullable(skillDefinitions.get(name));
    }

    /**
     * Create example skills directory structure
     */
    private void createExampleSkills() {
        try {
            // Create example greeting skill
            SkillDefinition greeting = SkillDefinition.builder()
                    .name("greeting")
                    .version("1.0.0")
                    .author("Nanobot")
                    .description("Responds to common greetings")
                    .triggerPattern("hello|hi|hey")
                    .enabled(true)
                    .responses(List.of(
                            "Hello! How can I help you today?",
                            "Hi there! What can I do for you?",
                            "Hey! How's it going?"
                    ))
                    .build();

            Path greetingPath = skillsDir.resolve("greeting.json");
            objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValue(greetingPath.toFile(), greeting);

            // Create example help skill
            SkillDefinition help = SkillDefinition.builder()
                    .name("help")
                    .version("1.0.0")
                    .author("Nanobot")
                    .description("Provides help information")
                    .triggerPattern("help|how to|what can you")
                    .enabled(true)
                    .responses(List.of(
                            "I can help you with various tasks like:\n" +
                            "- Reading and writing files\n" +
                            "- Executing shell commands\n" +
                            "- Searching the web\n" +
                            "- Sending messages\n" +
                            "- Creating scheduled tasks\n\n" +
                            "Just ask me what you need!"
                    ))
                    .build();

            Path helpPath = skillsDir.resolve("help.json");
            objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValue(helpPath.toFile(), help);

            log.info("Created example skill files in: {}", skillsDir);

        } catch (IOException e) {
            log.error("Failed to create example skills", e);
        }
    }

    /**
     * Skill definition loaded from JSON
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class SkillDefinition {
        private String name;
        private String version;
        private String author;
        private String description;
        private String triggerPattern;
        private boolean enabled;
        private List<String> responses;
        private Map<String, Object> config;
    }

    /**
     * Simple skill implementation from definition
     */
    private static class SimpleSkill implements Skill {

        private final SkillDefinition definition;
        private final Random random = new Random();

        public SimpleSkill(SkillDefinition definition) {
            this.definition = definition;
        }

        @Override
        public String getName() {
            return definition.getName();
        }

        @Override
        public String getDescription() {
            return definition.getDescription();
        }

        @Override
        public String getVersion() {
            return definition.getVersion();
        }

        @Override
        public String getAuthor() {
            return definition.getAuthor();
        }

        @Override
        public boolean isEnabled() {
            return definition.isEnabled();
        }

        @Override
        public reactor.core.publisher.Mono<OutboundMessage> execute(Session session,
                                                                        com.nanobot.bus.InboundMessage message,
                                                                        Map<String, Object> parameters) {
            return reactor.core.publisher.Mono.fromCallable(() -> {
                // Pick a random response
                String response = definition.getResponses().get(
                        random.nextInt(definition.getResponses().size())
                );

                return OutboundMessage.reply(
                        message.getChannel(),
                        message.getChatId(),
                        response,
                        message.getId()
                );

            }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic());
        }

        @Override
        public String getTriggerPattern() {
            return definition.getTriggerPattern();
        }

        @Override
        public Map<String, Object> getMetadata() {
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("config", definition.getConfig());
            return metadata;
        }
    }

    /**
     * Execute a skill by name
     */
    public reactor.core.publisher.Mono<OutboundMessage> executeSkill(String name,
                                                                     Session session,
                                                                     com.nanobot.bus.InboundMessage message,
                                                                     Map<String, Object> parameters) {
        return getSkill(name)
                .map(skill -> skill.execute(session, message, parameters))
                .orElse(reactor.core.publisher.Mono.just(
                        OutboundMessage.reply(
                                message.getChannel(),
                                message.getChatId(),
                                "Skill not found: " + name,
                                message.getId()
                        )
                ));
    }

    /**
     * Get skills summary
     */
    public String getSkillsSummary() {
        if (loadedSkills.isEmpty()) {
            return "No skills loaded.";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Loaded Skills:\n\n");

        for (Skill skill : loadedSkills) {
            sb.append(String.format("- %s (v%s) by %s\n",
                    skill.getName(),
                    skill.getVersion(),
                    skill.getAuthor()));
            sb.append(String.format("  %s\n", skill.getDescription()));
            if (skill.getTriggerPattern() != null) {
                sb.append(String.format("  Trigger: %s\n", skill.getTriggerPattern()));
            }
            sb.append("\n");
        }

        return sb.toString();
    }
}
