package com.nanobot.agent.tools;

import com.nanobot.config.NanobotProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Unit tests for ShellTool
 */
@DisplayName("ShellTool Tests")
class ShellToolTest {

    @Mock
    private NanobotProperties properties;

    @Mock
    private NanobotProperties.Tools toolsProperties;

    private ShellTool shellTool;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        // Setup mock properties
        when(properties.getTools()).thenReturn(toolsProperties);
        when(toolsProperties.getShellTimeout()).thenReturn(5);
        when(toolsProperties.getShellAllowedCommands()).thenReturn("echo|ls|pwd|date");
        when(toolsProperties.getShellBlockedCommands()).thenReturn("(rm -rf|format|mkfs)");

        shellTool = new ShellTool(properties);
        shellTool.initialize();
    }

    @Test
    @DisplayName("Should get tool name")
    void testGetName() {
        assertThat(shellTool.getName()).isEqualTo("shell");
    }

    @Test
    @DisplayName("Should get tool description")
    void testGetDescription() {
        assertThat(shellTool.getDescription()).isEqualTo("Execute shell commands with timeout and safety checks");
    }

    @Test
    @DisplayName("Should get tool parameters schema")
    void testGetParameters() {
        String params = shellTool.getParameters();

        assertThat(params).isNotEmpty();
        assertThat(params).contains("\"action\"");
        assertThat(params).contains("\"command\"");
        assertThat(params).contains("\"timeout\"");
    }

    @Test
    @DisplayName("Should get tool category")
    void testGetCategory() {
        assertThat(shellTool.getCategory()).isEqualTo("shell");
    }

    @Test
    @DisplayName("Should validate parameters with missing command")
    void testValidateMissingCommand() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", "execute");

        List<String> errors = shellTool.validateParams(params);

        assertThat(errors).isNotEmpty();
        assertThat(errors).anyMatch(e -> e.contains("command is required"));
    }

    @Test
    @DisplayName("Should validate parameters with null command")
    void testValidateNullCommand() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", "execute");
        params.put("command", null);

        List<String> errors = shellTool.validateParams(params);

        assertThat(errors).isNotEmpty();
        assertThat(errors).anyMatch(e -> e.contains("command is required"));
    }

    @Test
    @DisplayName("Should validate parameters with empty command")
    void testValidateEmptyCommand() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", "execute");
        params.put("command", "");

        List<String> errors = shellTool.validateParams(params);

        assertThat(errors).isNotEmpty();
        assertThat(errors).anyMatch(e -> e.contains("command is required"));
    }

    @Test
    @DisplayName("Should detect blocked commands")
    void testDetectBlockedCommands() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", "execute");
        params.put("command", "rm -rf /");

        List<String> errors = shellTool.validateParams(params);

        assertThat(errors).isNotEmpty();
        assertThat(errors).anyMatch(e -> e.contains("blocked pattern"));
    }

    @Test
    @DisplayName("Should detect dangerous format commands")
    void testDetectFormatCommands() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", "execute");
        params.put("command", "format c:");

        List<String> errors = shellTool.validateParams(params);

        assertThat(errors).isNotEmpty();
        assertThat(errors).anyMatch(e -> e.contains("blocked pattern"));
    }

    @Test
    @DisplayName("Should validate valid parameters")
    void testValidateValidParameters() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", "execute");
        params.put("command", "echo hello");

        List<String> errors = shellTool.validateParams(params);

        assertThat(errors).isEmpty();
    }

    @Nested
    @DisplayName("Command Execution Tests")
    class CommandExecutionTests {

        @Test
        @DisplayName("Should execute simple echo command")
        void testExecuteEchoCommand() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "execute");
            params.put("command", "echo 'Hello, World!'");

            String result = shellTool.execute(params).block();

            assertThat(result).contains("Hello, World!");
        }

        @Test
        @DisplayName("Should execute date command")
        void testExecuteDateCommand() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "execute");
            params.put("command", "date");

            String result = shellTool.execute(params).block();

            assertThat(result).isNotEmpty();
            assertThat(result).doesNotContain("Error");
        }

        @Test
        @DisplayName("Should execute pwd command")
        void testExecutePwdCommand() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "execute");
            params.put("command", "pwd");

            String result = shellTool.execute(params).block();

            assertThat(result).isNotEmpty();
            assertThat(result).doesNotContain("Error");
        }

        @Test
        @DisplayName("Should execute ls command")
        void testExecuteLsCommand() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "execute");
            params.put("command", "ls");

            String result = shellTool.execute(params).block();

            assertThat(result).isNotEmpty();
        }

        @Test
        @DisplayName("Should handle command with custom timeout")
        void testCommandWithCustomTimeout() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "execute");
            params.put("command", "sleep 1 && echo done");
            params.put("timeout", 3);

            String result = shellTool.execute(params).block();

            assertThat(result).contains("done");
        }

        @Test
        @DisplayName("Should handle command timeout")
        void testCommandTimeout() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "execute");
            params.put("command", "sleep 10");

            String result = shellTool.execute(params).block();

            assertThat(result).contains("Error");
            assertThat(result).contains("timed out");
        }

        @Test
        @DisplayName("Should handle invalid command")
        void testInvalidCommand() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "execute");
            params.put("command", "invalid_command_xyz");

            String result = shellTool.execute(params).block();

            assertThat(result).contains("Error");
        }

        @Test
        @DisplayName("Should handle command with working directory")
        void testCommandWithWorkingDir() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "execute");
            params.put("command", "pwd");
            params.put("working_dir", "/tmp");

            String result = shellTool.execute(params).block();

            assertThat(result).isNotEmpty();
        }
    }

    @Nested
    @DisplayName("Security Tests")
    class SecurityTests {

        @Test
        @DisplayName("Should reject blocked commands")
        void testRejectBlockedCommands() {
            String[] blockedCommands = {
                    "rm -rf /",
                    "format c:",
                    "mkfs /dev/sda1",
                    "dd if=/dev/zero of=/dev/sda"
            };

            for (String cmd : blockedCommands) {
                Map<String, Object> params = new HashMap<>();
                params.put("action", "execute");
                params.put("command", cmd);

                String result = shellTool.execute(params).block();

                assertThat(result).contains("Error");
            }
        }

        @Test
        @DisplayName("Should reject commands not matching allowed pattern")
        void testRejectNotAllowedCommands() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "execute");
            params.put("command", "sudo apt-get install");

            String result = shellTool.execute(params).block();

            assertThat(result).contains("Error");
            assertThat(result).contains("not allowed");
        }

        @Test
        @DisplayName("Should allow commands matching allowed pattern")
        void testAllowMatchingCommands() {
            String[] allowedCommands = {
                    "echo test",
                    "ls -la",
                    "pwd",
                    "date",
                    "cat file.txt"
            };

            for (String cmd : allowedCommands) {
                Map<String, Object> params = new HashMap<>();
                params.put("action", "execute");
                params.put("command", cmd);

                String result = shellTool.execute(params).block();

                // Should not contain "not allowed" error
                assertThat(result).doesNotContain("not allowed by security policy");
            }
        }
    }

    @Nested
    @DisplayName("Additional Methods Tests")
    class AdditionalMethodsTests {

        @Test
        @DisplayName("Should execute simple command and return exit code")
        void testExecuteSimple() {
            AtomicInteger result = new AtomicInteger();
            shellTool.executeSimple("echo test")
                    .subscribe(result::set);

            assertThat(result.get()).isEqualTo(0);
        }

        @Test
        @DisplayName("Should execute and return lines")
        void testExecuteLines() {
            List<String> lines = shellTool.executeLines("echo -e 'line1\\nline2\\nline3'").block();

            assertThat(lines).isNotNull();
            assertThat(lines).hasSizeGreaterThanOrEqualTo(1);
        }

        @Test
        @DisplayName("Should get available shells")
        void testGetAvailableShells() {
            List<String> shells = shellTool.getAvailableShells();

            assertThat(shells).isNotEmpty();
            if (System.getProperty("os.name").toLowerCase().contains("win")) {
                assertThat(shells).contains("cmd.exe");
            }
        }
    }

    @Test
    @DisplayName("Should handle null action parameter")
    void testNullActionParameter() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", null);
        params.put("command", "echo test");

        String result = shellTool.execute(params).block();

        assertThat(result).contains("Error");
        assertThat(result).contains("Unknown action");
    }

    @Test
    @DisplayName("Should handle empty action parameter")
    void testEmptyActionParameter() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", "");
        params.put("command", "echo test");

        String result = shellTool.execute(params).block();

        assertThat(result).contains("Error");
        assertThat(result).contains("Unknown action");
    }

    @Test
    @DisplayName("Should handle timeout parameter as string")
    void testTimeoutAsString() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", "execute");
        params.put("command", "echo test");
        params.put("timeout", "5");

        String result = shellTool.execute(params).block();

        assertThat(result).contains("test");
    }

    @Test
    @DisplayName("Should handle command with pipes")
    void testCommandWithPipes() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", "execute");
        params.put("command", "echo 'hello' | wc -c");

        String result = shellTool.execute(params).block();

        assertThat(result).isNotEmpty();
    }

    @Test
    @DisplayName("Should handle command with environment variables")
    void testCommandWithEnvVars() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", "execute");
        params.put("command", "echo $HOME");

        String result = shellTool.execute(params).block();

        assertThat(result).isNotEmpty();
    }
}
