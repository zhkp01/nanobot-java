package com.nanobot.agent.tools;

import com.nanobot.config.NanobotProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Shell command execution tool
 * Executes shell commands with timeout and safety checks
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShellTool implements Tool {

    private final NanobotProperties properties;

    private int timeoutSeconds;
    private Pattern allowedPattern;
    private Pattern blockedPattern;

    @PostConstruct
    public void initialize() {
        timeoutSeconds = properties.getTools().getShellTimeout();

        String allowed = properties.getTools().getShellAllowedCommands();
        allowedPattern = allowed != null && !allowed.isEmpty()
                ? Pattern.compile(allowed)
                : Pattern.compile(".*");

        String blocked = properties.getTools().getShellBlockedCommands();
        blockedPattern = blocked != null && !blocked.isEmpty()
                ? Pattern.compile(blocked)
                : Pattern.compile("^$"); // Match nothing by default

        log.info("ShellTool initialized. Timeout: {}s, Allowed: {}, Blocked: {}",
                timeoutSeconds, allowed, blocked);
    }

    @Override
    public String getName() {
        return "shell";
    }

    @Override
    public String getDescription() {
        return "Execute shell commands with timeout and safety checks";
    }

    @Override
    public String getParameters() {
        return """
                {
                  "type": "object",
                  "properties": {
                    "command": {
                      "type": "string",
                      "description": "Shell command to execute"
                    },
                    "timeout": {
                      "type": "number",
                      "description": "Timeout in seconds (optional, defaults to configured value)"
                    },
                    "working_dir": {
                      "type": "string",
                      "description": "Working directory (optional)"
                    }
                  },
                  "required": ["command"]
                }
                """;
    }

    @Override
    public List<String> validateParams(Map<String, Object> parameters) {
        List<String> errors = new ArrayList<>();

        String command = (String) parameters.get("command");

        if (command == null || command.isEmpty()) {
            errors.add("command is required");
        }

        // Safety check for blocked commands
        if (command != null && blockedPattern.matcher(command).find()) {
            errors.add("command contains blocked pattern: " + command);
        }

        // Safety check for dangerous patterns
        if (command != null) {
            String lower = command.toLowerCase();
            if (lower.contains("rm -rf /") || lower.contains("format c:")) {
                errors.add("command contains dangerous pattern: " + command);
            }
        }

        return errors;
    }

    @Override
    public reactor.core.publisher.Mono<String> execute(Map<String, Object> parameters) {
        return reactor.core.publisher.Mono.fromCallable(() -> {
            String command = (String) parameters.get("command");

            // Check if command matches allowed pattern
            if (!allowedPattern.matcher(command).matches()) {
                return "Error: Command not allowed by security policy: " + command;
            }

            // Parse timeout
            Integer timeout = (Integer) parameters.get("timeout");
            int actualTimeout = timeout != null ? timeout : timeoutSeconds;

            // Parse working directory
            String workingDir = (String) parameters.get("working_dir");
            java.io.File workDir = null;
            if (workingDir != null && !workingDir.isEmpty()) {
                workDir = new java.io.File(workingDir);
                if (!workDir.exists() || !workDir.isDirectory()) {
                    return "Error: Working directory does not exist: " + workingDir;
                }
            }

            return executeCommand(command, actualTimeout, workDir);

        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .doOnError(e -> log.error("ShellTool error: {}", e.getMessage()));
    }

    @Override
    public String getCategory() {
        return "shell";
    }

    private String executeCommand(String command, int timeoutSeconds, java.io.File workingDir) {
        ProcessBuilder processBuilder = new ProcessBuilder();

        // Determine shell based on OS
        boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");
        if (isWindows) {
            processBuilder.command("cmd.exe", "/c", command);
        } else {
            processBuilder.command("sh", "-c", command);
        }

        if (workingDir != null) {
            processBuilder.directory(workingDir);
        }

        // Redirect error stream to output
        processBuilder.redirectErrorStream(true);

        try {
            Process process = processBuilder.start();

            StringBuilder output = new StringBuilder();
            StringBuilder errorOutput = new StringBuilder();

            // Read output
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {

                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            }

            // Wait for process with timeout
            boolean finished = process.waitFor(timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS);

            if (!finished) {
                process.destroyForcibly();
                return "Error: Command timed out after " + timeoutSeconds + " seconds";
            }

            int exitCode = process.exit();

            if (exitCode == 0) {
                String result = output.toString();
                return result.isEmpty() ? "Command executed successfully (no output)" : result;
            } else {
                return "Error: Command failed with exit code " + exitCode + "\n" +
                       "Output: " + output.toString();
            }

        } catch (IOException e) {
            return "Error executing command (IO exception): " + e.getMessage();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Error: Command execution interrupted: " + e.getMessage();
        }
    }

    /**
     * Execute a command and return only the exit code
     */
    public reactor.core.publisher.Mono<Integer> executeSimple(String command) {
        return reactor.core.publisher.Mono.fromCallable(() -> {
            ProcessBuilder processBuilder = new ProcessBuilder();

            boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");
            if (isWindows) {
                processBuilder.command("cmd.exe", "/c", command);
            } else {
                processBuilder.command("sh", "-c", command);
            }

            processBuilder.redirectErrorStream(true);

            Process process = processBuilder.start();
            process.waitFor(timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS);

            if (!process.isAlive()) {
                return process.exitCode();
            }

            process.destroyForcibly();
            return -1; // Timed out

        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic());
    }

    /**
     * Execute a command and return output lines
     */
    public reactor.core.publisher.Mono<List<String>> executeLines(String command) {
        return execute(command).map(output -> {
            return List.of(output.split("\n"));
        });
    }

    /**
     * Get available shells
     */
    public List<String> getAvailableShells() {
        List<String> shells = new ArrayList<>();

        // Check for common shells
        String[] commonShells = {"sh", "bash", "zsh", "fish"};
        for (String shell : commonShells) {
            try {
                Process process = Runtime.getRuntime().exec(new String[]{"which", shell});
                if (process.waitFor() == 0) {
                    shells.add(shell);
                }
            } catch (Exception e) {
                // Ignore
            }
        }

        if (System.getProperty("os.name").toLowerCase().contains("win")) {
            shells.add("cmd.exe");
            shells.add("powershell.exe");
        }

        return shells;
    }
}
