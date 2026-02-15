package com.nanobot.session;

import com.nanobot.config.NanobotProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Manages conversation sessions
 * Handles session creation, retrieval, expiration, and persistence
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionManager {

    private final NanobotProperties properties;

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Map<String, String> userIdToSessionId = new ConcurrentHashMap<>();

    private Path storagePath;

    @PostConstruct
    public void initialize() {
        log.info("Initializing Session Manager...");

        // Setup storage path
        String path = properties.getSession().getStoragePath();
        storagePath = Paths.get(path).toAbsolutePath();

        try {
            Files.createDirectories(storagePath);
            log.info("Session storage path: {}", storagePath);

            // Load existing sessions if persistence is enabled
            if (properties.getSession().isPersistenceEnabled()) {
                loadSessions();
            }

        } catch (IOException e) {
            log.error("Failed to create session storage directory: {}", storagePath, e);
        }

        log.info("Session Manager initialized with {} sessions", sessions.size());
    }

    /**
     * Get or create a session for a session ID
     */
    public Session getSession(String sessionId) {
        return sessions.computeIfAbsent(sessionId, id -> {
            Session session = new Session(id);
            log.debug("Created new session: {}", sessionId);
            return session;
        });
    }

    /**
     * Get a session without creating
     */
    public Optional<Session> findSession(String sessionId) {
        return Optional.ofNullable(sessions.get(sessionId));
    }

    /**
     * Create a new session
     */
    public Session createSession(String sessionId, String channel, String userId, String userName) {
        Session session = new Session(sessionId);
        session.setChannel(channel);
        session.setUserId(userId);
        session.setUserName(userName);

        sessions.put(sessionId, session);
        userIdToSessionId.put(userId, sessionId);

        log.info("Created session: {} for user {} in channel {}", sessionId, userName, channel);

        // Save if persistence is enabled
        if (properties.getSession().isPersistenceEnabled()) {
            saveSession(session);
        }

        return session;
    }

    /**
     * Get session by user ID
     */
    public Optional<Session> getSessionByUser(String userId) {
        String sessionId = userIdToSessionId.get(userId);
        return sessionId != null ? Optional.ofNullable(sessions.get(sessionId)) : Optional.empty();
    }

    /**
     * Delete a session
     */
    public void deleteSession(String sessionId) {
        Session session = sessions.remove(sessionId);
        if (session != null) {
            userIdToSessionId.remove(session.getUserId());

            // Delete persisted file
            if (properties.getSession().isPersistenceEnabled()) {
                deleteSessionFile(sessionId);
            }

            log.info("Deleted session: {}", sessionId);
        }
    }

    /**
     * Clear all sessions
     */
    public void clearAllSessions() {
        sessions.clear();
        userIdToSessionId.clear();

        // Clear persisted files
        if (properties.getSession().isPersistenceEnabled()) {
            clearSessionFiles();
        }

        log.info("Cleared all sessions");
    }

    /**
     * Get all active sessions
     */
    public List<Session> getActiveSessions() {
        long timeout = properties.getSession().getTimeout();
        return sessions.values().stream()
                .filter(session -> session.isActive(timeout))
                .collect(Collectors.toList());
    }

    /**
     * Get all sessions
     */
    public List<Session> getAllSessions() {
        return new ArrayList<>(sessions.values());
    }

    /**
     * Get active session count
     */
    public int getActiveSessionCount() {
        long timeout = properties.getSession().getTimeout();
        return (int) sessions.values().stream()
                .filter(session -> session.isActive(timeout))
                .count();
    }

    /**
     * Get total session count
     */
    public int getTotalSessionCount() {
        return sessions.size();
    }

    /**
     * Expire old sessions (scheduled task)
     */
    @Scheduled(fixedRate = 60000) // Every minute
    public void expireOldSessions() {
        long timeout = properties.getSession().getTimeout();
        int maxSessions = properties.getSession().getMaxSessions();

        List<String> toRemove = sessions.values().stream()
                .filter(session -> session.isExpired(timeout))
                .map(Session::getSessionId)
                .toList();

        for (String sessionId : toRemove) {
            deleteSession(sessionId);
        }

        // Also remove oldest if too many sessions
        if (sessions.size() > maxSessions) {
            List<Session> sortedByAge = sessions.values().stream()
                    .sorted(Comparator.comparing(Session::getLastActivity))
                    .toList();

            int toRemoveCount = sessions.size() - maxSessions;
            for (int i = 0; i < toRemoveCount; i++) {
                deleteSession(sortedByAge.get(i).getSessionId());
            }
        }

        if (!toRemove.isEmpty()) {
            log.debug("Expired {} sessions", toRemove.size());
        }
    }

    /**
     * Save a session to disk
     */
    public void saveSession(Session session) {
        if (!properties.getSession().isPersistenceEnabled()) {
            return;
        }

        try {
            Path sessionFile = getSessionFilePath(session.getSessionId());
            Files.writeString(sessionFile, session.toJson());
            log.trace("Saved session: {}", session.getSessionId());
        } catch (IOException e) {
            log.error("Failed to save session: {}", session.getSessionId(), e);
        }
    }

    /**
     * Load all sessions from disk
     */
    private void loadSessions() {
        try {
            if (!Files.exists(storagePath)) {
                return;
            }

            Files.list(storagePath)
                    .filter(path -> path.toString().endsWith(".json"))
                    .forEach(path -> {
                        try {
                            String json = Files.readString(path);
                            Session session = Session.fromJson(json);
                            sessions.put(session.getSessionId(), session);

                            if (session.getUserId() != null) {
                                userIdToSessionId.put(session.getUserId(), session.getSessionId());
                            }
                        } catch (Exception e) {
                            log.error("Failed to load session from file: {}", path, e);
                        }
                    });

            log.info("Loaded {} sessions from disk", sessions.size());

        } catch (IOException e) {
            log.error("Failed to load sessions from disk", e);
        }
    }

    /**
     * Delete a session file
     */
    private void deleteSessionFile(String sessionId) {
        try {
            Path sessionFile = getSessionFilePath(sessionId);
            Files.deleteIfExists(sessionFile);
        } catch (IOException e) {
            log.error("Failed to delete session file: {}", sessionId, e);
        }
    }

    /**
     * Clear all session files
     */
    private void clearSessionFiles() {
        try {
            Files.list(storagePath)
                    .filter(path -> path.toString().endsWith(".json"))
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException e) {
                            log.error("Failed to delete session file: {}", path, e);
                        }
                    });
        } catch (IOException e) {
            log.error("Failed to clear session files", e);
        }
    }

    private Path getSessionFilePath(String sessionId) {
        return storagePath.resolve(sanitizeFilename(sessionId) + ".json");
    }

    private String sanitizeFilename(String filename) {
        return filename.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    @PreDestroy
    public void shutdown() {
        log.info("Shutting down Session Manager...");

        // Save all sessions
        if (properties.getSession().isPersistenceEnabled()) {
            for (Session session : sessions.values()) {
                saveSession(session);
            }
        }

        log.info("Session Manager shutdown complete");
    }
}
