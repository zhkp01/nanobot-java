package com.nanobot.session;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nanobot.config.NanobotProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stores and retrieves persistent memories across sessions
 * Manages MEMORY.md and HISTORY.md files
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MemoryStore {

    private final NanobotProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private Path workspacePath;
    private Path memoryFilePath;
    private Path historyFilePath;

    private final Map<String, MemoryEntry> memoryCache = new ConcurrentHashMap<>();
    private final List<HistoryEntry> history = new ArrayList<>();

    @PostConstruct
    public void initialize() {
        log.info("Initializing Memory Store...");

        // Setup workspace path
        workspacePath = Paths.get(properties.getWorkspace().getPath()).toAbsolutePath();
        memoryFilePath = workspacePath.resolve(properties.getWorkspace().getMemoryFile());
        historyFilePath = workspacePath.resolve(properties.getWorkspace().getHistoryFile());

        try {
            Files.createDirectories(workspacePath);

            // Load existing memory and history
            loadMemory();
            loadHistory();

            log.info("Memory Store initialized. Workspace: {}", workspacePath);
            log.info("Loaded {} memory entries, {} history entries",
                    memoryCache.size(), history.size());

        } catch (IOException e) {
            log.error("Failed to initialize Memory Store", e);
        }
    }

    /**
     * Get memory for a specific session
     */
    public String getMemory(String sessionId) {
        StringBuilder sb = new StringBuilder();

        // Get global memory
        List<MemoryEntry> globalMemory = memoryCache.values().stream()
                .filter(entry -> entry.isGlobal())
                .sorted(Comparator.comparing(MemoryEntry::getTimestamp).reversed())
                .limit(10)
                .toList();

        if (!globalMemory.isEmpty()) {
            sb.append("Global Memory:\n");
            for (MemoryEntry entry : globalMemory) {
                sb.append("- ").append(entry.getContent()).append("\n");
            }
            sb.append("\n");
        }

        // Get session-specific memory
        List<MemoryEntry> sessionMemory = memoryCache.values().stream()
                .filter(entry -> sessionId.equals(entry.getSessionId()))
                .sorted(Comparator.comparing(MemoryEntry::getTimestamp).reversed())
                .limit(5)
                .toList();

        if (!sessionMemory.isEmpty()) {
            sb.append("Session Memory:\n");
            for (MemoryEntry entry : sessionMemory) {
                sb.append("- ").append(entry.getContent()).append("\n");
            }
        }

        return sb.toString();
    }

    /**
     * Add a memory entry
     */
    public void addMemory(String sessionId, String content, boolean isGlobal) {
        MemoryEntry entry = MemoryEntry.builder()
                .id(UUID.randomUUID().toString())
                .sessionId(sessionId)
                .content(content)
                .global(isGlobal)
                .timestamp(Instant.now())
                .build();

        memoryCache.put(entry.getId(), entry);

        log.debug("Added memory entry: {} (global: {})", entry.getId(), isGlobal);

        // Save immediately
        if (isGlobal) {
            saveMemory();
        }
    }

    /**
     * Add a memory entry (default to session-specific)
     */
    public void addMemory(String sessionId, String content) {
        addMemory(sessionId, content, false);
    }

    /**
     * Delete a memory entry
     */
    public void deleteMemory(String memoryId) {
        MemoryEntry removed = memoryCache.remove(memoryId);
        if (removed != null) {
            saveMemory();
            log.debug("Deleted memory entry: {}", memoryId);
        }
    }

    /**
     * Clear all memory
     */
    public void clearMemory() {
        memoryCache.clear();
        saveMemory();
        log.info("Cleared all memory");
    }

    /**
     * Add a history entry
     */
    public void addHistory(String sessionId, String message, String role) {
        HistoryEntry entry = HistoryEntry.builder()
                .id(UUID.randomUUID().toString())
                .sessionId(sessionId)
                .message(message)
                .role(role)
                .timestamp(Instant.now())
                .build();

        history.add(entry);

        // Keep history size manageable
        while (history.size() > 1000) {
            history.remove(0);
        }

        log.trace("Added history entry: {}", entry.getId());
    }

    /**
     * Get history for a session
     */
    public String getHistory(String sessionId) {
        return history.stream()
                .filter(entry -> sessionId.equals(entry.getSessionId()))
                .sorted(Comparator.comparing(HistoryEntry::getTimestamp))
                .limit(20)
                .map(entry -> String.format("[%s] %s: %s",
                        entry.getTimestamp(),
                        entry.getRole(),
                        entry.getMessage()))
                .collect(StringBuilder::new,
                        StringBuilder::append,
                        StringBuilder::append)
                .toString();
    }

    /**
     * Get all memory
     */
    public List<MemoryEntry> getAllMemory() {
        return new ArrayList<>(memoryCache.values());
    }

    /**
     * Search memory
     */
    public List<MemoryEntry> searchMemory(String query) {
        String lowerQuery = query.toLowerCase();
        return memoryCache.values().stream()
                .filter(entry -> entry.getContent().toLowerCase().contains(lowerQuery))
                .sorted(Comparator.comparing(MemoryEntry::getTimestamp).reversed())
                .toList();
    }

    /**
     * Save memory to file
     */
    public void saveMemory() {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("# Memory\n\n");

            List<MemoryEntry> entries = memoryCache.values().stream()
                    .sorted(Comparator.comparing(MemoryEntry::getTimestamp).reversed())
                    .toList();

            for (MemoryEntry entry : entries) {
                sb.append(String.format("- %s [%s]\n", entry.getContent(),
                        entry.isGlobal() ? "global" : entry.getSessionId()));
            }

            Files.writeString(memoryFilePath, sb.toString());
            log.trace("Saved memory to: {}", memoryFilePath);

        } catch (IOException e) {
            log.error("Failed to save memory", e);
        }
    }

    /**
     * Load memory from file
     */
    private void loadMemory() {
        try {
            if (!Files.exists(memoryFilePath)) {
                return;
            }

            String content = Files.readString(memoryFilePath);
            String[] lines = content.split("\n");

            for (String line : lines) {
                line = line.trim();
                if (line.startsWith("- ")) {
                    String memContent = line.substring(2);
                    boolean isGlobal = memContent.contains("[global]");
                    MemoryEntry entry = MemoryEntry.builder()
                            .id(UUID.randomUUID().toString())
                            .content(memContent.replaceAll(" \\[.*\\]", "").trim())
                            .global(isGlobal)
                            .timestamp(Instant.now())
                            .build();
                    memoryCache.put(entry.getId(), entry);
                }
            }

        } catch (IOException e) {
            log.error("Failed to load memory", e);
        }
    }

    /**
     * Save history to file
     */
    public void saveHistory() {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("# History\n\n");

            for (HistoryEntry entry : history) {
                sb.append(String.format("%s [%s] %s: %s\n",
                        entry.getTimestamp(),
                        entry.getSessionId(),
                        entry.getRole(),
                        entry.getMessage()));
            }

            Files.writeString(historyFilePath, sb.toString());
            log.trace("Saved history to: {}", historyFilePath);

        } catch (IOException e) {
            log.error("Failed to save history", e);
        }
    }

    /**
     * Load history from file
     */
    private void loadHistory() {
        try {
            if (!Files.exists(historyFilePath)) {
                return;
            }

            String content = Files.readString(historyFilePath);
            String[] lines = content.split("\n");

            for (String line : lines) {
                if (!line.startsWith("#") && !line.trim().isEmpty()) {
                    // Parse: timestamp [sessionId] role: message
                    try {
                        int bracketStart = line.indexOf("[");
                        int bracketEnd = line.indexOf("]");
                        if (bracketStart > 0 && bracketEnd > bracketStart) {
                            String timestampStr = line.substring(0, bracketStart).trim();
                            String sessionId = line.substring(bracketStart + 1, bracketEnd);
                            String rest = line.substring(bracketEnd + 1).trim();
                            int colonPos = rest.indexOf(":");
                            if (colonPos > 0) {
                                String role = rest.substring(0, colonPos).trim();
                                String message = rest.substring(colonPos + 1).trim();

                                HistoryEntry entry = HistoryEntry.builder()
                                        .id(UUID.randomUUID().toString())
                                        .sessionId(sessionId)
                                        .message(message)
                                        .role(role)
                                        .timestamp(Instant.parse(timestampStr))
                                        .build();
                                history.add(entry);
                            }
                        }
                    } catch (Exception e) {
                        log.trace("Failed to parse history line: {}", line);
                    }
                }
            }

        } catch (IOException e) {
            log.error("Failed to load history", e);
        }
    }

    /**
     * Auto-save (scheduled)
     */
    @Scheduled(fixedRateString = "${nanobot.workspace.auto-save-interval:60}000")
    public void autoSave() {
        saveMemory();
        saveHistory();
        log.debug("Auto-saved memory and history");
    }

    /**
     * Memory entry
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class MemoryEntry {
        private String id;
        private String sessionId;
        private String content;
        private boolean global;
        private Instant timestamp;
    }

    /**
     * History entry
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class HistoryEntry {
        private String id;
        private String sessionId;
        private String message;
        private String role;
        private Instant timestamp;
    }
}
