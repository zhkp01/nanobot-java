package com.nanobot.agent.tools;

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
 * File operations tool
 * Supports read, write, edit, list directory, delete
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FileTool implements Tool {

    private final NanobotProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private String workspacePath;
    private Set<String> allowedPaths;
    private Set<String> blockedPaths;

    @PostConstruct
    public void initialize() {
        workspacePath = properties.getTools().getWorkspacePath();
        allowedPaths = parsePaths(properties.getTools().getFileAllowedPaths());
        blockedPaths = parsePaths(properties.getTools().getFileBlockedPaths());

        log.info("FileTool initialized. Workspace: {}, Allowed: {}, Blocked: {}",
                workspacePath, allowedPaths, blockedPaths);
    }

    @Override
    public String getName() {
        return "file";
    }

    @Override
    public String getDescription() {
        return "Perform file operations: read, write, edit, list, and delete files";
    }

    @Override
    public String getParameters() {
        return """
                {
                  "type": "object",
                  "properties": {
                    "action": {
                      "type": "string",
                      "enum": ["read", "write", "edit", "list", "delete", "exists"],
                      "description": "The file operation to perform"
                    },
                    "path": {
                      "type": "string",
                      "description": "File or directory path (relative to workspace)"
                    },
                    "content": {
                      "type": "string",
                      "description": "Content to write (for write/edit actions)"
                    },
                    "pattern": {
                      "type": "string",
                      "description": "Search pattern (for edit action)"
                    },
                    "replacement": {
                      "type": "string",
                      "description": "Replacement text (for edit action)"
                    },
                    "lines": {
                      "type": "number",
                      "description": "Number of lines to read from end of file (for read action)"
                    }
                  },
                  "required": ["action", "path"]
                }
                """;
    }

    @Override
    public List<String> validateParams(Map<String, Object> parameters) {
        List<String> errors = new ArrayList<>();

        String action = (String) parameters.get("action");
        String path = (String) parameters.get("path");

        if (action == null || action.isEmpty()) {
            errors.add("action is required");
        }

        if (path == null || path.isEmpty()) {
            errors.add("path is required");
        }

        // Validate action-specific parameters
        if ("write".equals(action) || "edit".equals(action)) {
            if (parameters.get("content") == null) {
                errors.add("content is required for write/edit actions");
            }
        }

        if ("edit".equals(action)) {
            if (parameters.get("pattern") == null) {
                errors.add("pattern is required for edit action");
            }
            if (parameters.get("replacement") == null) {
                errors.add("replacement is required for edit action");
            }
        }

        return errors;
    }

    @Override
    public reactor.core.publisher.Mono<String> execute(Map<String, Object> parameters) {
        return reactor.core.publisher.Mono.fromCallable(() -> {
            String action = (String) parameters.get("action");
            String path = (String) parameters.get("path");

            // Resolve and validate path
            Path fullPath = resolvePath(path);
            if (!isPathAllowed(fullPath)) {
                return "Error: Path not allowed: " + path;
            }

            return switch (action.toLowerCase()) {
                case "read" -> readFile(fullPath, parameters);
                case "write" -> writeFile(fullPath, parameters);
                case "edit" -> editFile(fullPath, parameters);
                case "list" -> listDirectory(fullPath);
                case "delete" -> deleteFile(fullPath);
                case "exists" -> checkExists(fullPath);
                default -> "Error: Unknown action: " + action;
            };

        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .doOnError(e -> log.error("FileTool error: {}", e.getMessage()));
    }

    @Override
    public String getCategory() {
        return "file";
    }

    private String readFile(Path path, Map<String, Object> parameters) {
        try {
            if (!Files.exists(path)) {
                return "Error: File does not exist: " + path;
            }

            if (Files.isDirectory(path)) {
                return "Error: Path is a directory, not a file: " + path;
            }

            Integer lines = (Integer) parameters.get("lines");

            String content;
            if (lines != null && lines > 0) {
                // Read last N lines
                content = Files.readAllLines(path).stream()
                        .skip(Math.max(0, Files.readAllLines(path).size() - lines))
                        .collect(Collectors.joining("\n"));
            } else {
                content = Files.readString(path);
            }

            return content;

        } catch (IOException e) {
            return "Error reading file: " + e.getMessage();
        }
    }

    private String writeFile(Path path, Map<String, Object> parameters) {
        try {
            String content = (String) parameters.get("content");
            if (content == null) {
                return "Error: content is required";
            }

            // Create parent directories if needed
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }

            Files.writeString(path, content);
            return "File written successfully: " + path;

        } catch (IOException e) {
            return "Error writing file: " + e.getMessage();
        }
    }

    private String editFile(Path path, Map<String, Object> parameters) {
        try {
            if (!Files.exists(path)) {
                return "Error: File does not exist: " + path;
            }

            String pattern = (String) parameters.get("pattern");
            String replacement = (String) parameters.get("replacement");

            String content = Files.readString(path);
            String newContent = content.replace(pattern, replacement);

            if (newContent.equals(content)) {
                return "No matches found for pattern: " + pattern;
            }

            Files.writeString(path, newContent);
            return "File edited successfully. Pattern replaced.";

        } catch (IOException e) {
            return "Error editing file: " + e.getMessage();
        }
    }

    private String listDirectory(Path path) {
        try {
            if (!Files.exists(path)) {
                return "Error: Directory does not exist: " + path;
            }

            if (!Files.isDirectory(path)) {
                return "Error: Path is not a directory: " + path;
            }

            try (Stream<Path> stream = Files.list(path)) {
                List<String> entries = stream
                        .map(p -> {
                            String type = Files.isDirectory(p) ? "[DIR] " : "[FILE] ";
                            return type + p.getFileName();
                        })
                        .sorted()
                        .toList();

                return String.join("\n", entries);
            }

        } catch (IOException e) {
            return "Error listing directory: " + e.getMessage();
        }
    }

    private String deleteFile(Path path) {
        try {
            if (!Files.exists(path)) {
                return "Error: File does not exist: " + path;
            }

            if (Files.isDirectory(path)) {
                return "Error: Cannot delete directory with delete action. Use recursive delete if needed.";
            }

            Files.delete(path);
            return "File deleted successfully: " + path;

        } catch (IOException e) {
            return "Error deleting file: " + e.getMessage();
        }
    }

    private String checkExists(Path path) {
        boolean exists = Files.exists(path);
        return exists ? "Exists: " + path + (Files.isDirectory(path) ? " (directory)" : " (file)")
                     : "Does not exist: " + path;
    }

    private Path resolvePath(String path) {
        Path basePath = Paths.get(workspacePath).toAbsolutePath();

        if (path.startsWith("/")) {
            // Absolute path - still restrict to workspace
            return basePath.resolve(path.substring(1)).normalize();
        } else {
            // Relative path
            return basePath.resolve(path).normalize();
        }
    }

    private boolean isPathAllowed(Path path) {
        String pathStr = path.toString();

        // Check blocked paths
        for (String blocked : blockedPaths) {
            if (pathStr.contains(blocked)) {
                return false;
            }
        }

        // Check if within allowed paths
        for (String allowed : allowedPaths) {
            if (pathStr.startsWith(allowed)) {
                return true;
            }
        }

        return false;
    }

    private Set<String> parsePaths(String pathsStr) {
        if (pathsStr == null || pathsStr.isEmpty()) {
            return Set.of();
        }

        return Arrays.stream(pathsStr.split(","))
                .map(String::trim)
                .map(s -> Paths.get(s).toAbsolutePath().toString())
                .collect(Collectors.toSet());
    }
}
