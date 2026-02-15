package com.nanobot.agent.tools;

import com.nanobot.config.NanobotProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Unit tests for FileTool
 */
@DisplayName("FileTool Tests")
class FileToolTest {

    @Mock
    private NanobotProperties properties;

    @Mock
    private NanobotProperties.Tools toolsProperties;

    @Mock
    private NanobotProperties.Agent agentProperties;

    private FileTool fileTool;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        // Setup mock properties
        when(properties.getTools()).thenReturn(toolsProperties);
        when(properties.getAgent()).thenReturn(agentProperties);
        when(toolsProperties.getWorkspacePath()).thenReturn(tempDir.toString());
        when(toolsProperties.getFileAllowedPaths()).thenReturn(tempDir.toString());
        when(toolsProperties.getFileBlockedPaths()).thenReturn("/etc,/sys,/proc");

        fileTool = new FileTool(properties);
        fileTool.initialize();
    }

    @Test
    @DisplayName("Should get tool name")
    void testGetName() {
        assertThat(fileTool.getName()).isEqualTo("file");
    }

    @Test
    @DisplayName("Should get tool description")
    void testGetDescription() {
        assertThat(fileTool.getDescription()).isEqualTo("Perform file operations: read, write, edit, list, and delete files");
    }

    @Test
    @DisplayName("Should get tool parameters schema")
    void testGetParameters() {
        String params = fileTool.getParameters();

        assertThat(params).isNotEmpty();
        assertThat(params).contains("\"type\": \"object\"");
        assertThat(params).contains("\"action\"");
        assertThat(params).contains("\"path\"");
    }

    @Test
    @DisplayName("Should get tool category")
    void testGetCategory() {
        assertThat(fileTool.getCategory()).isEqualTo("file");
    }

    @Test
    @DisplayName("Should validate parameters with missing action")
    void testValidateMissingAction() {
        Map<String, Object> params = new HashMap<>();
        params.put("path", "test.txt");

        List<String> errors = fileTool.validateParams(params);

        assertThat(errors).isNotEmpty();
        assertThat(errors).anyMatch(e -> e.contains("action is required"));
    }

    @Test
    @DisplayName("Should validate parameters with missing path")
    void testValidateMissingPath() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", "read");

        List<String> errors = fileTool.validateParams(params);

        assertThat(errors).isNotEmpty();
        assertThat(errors).anyMatch(e -> e.contains("path is required"));
    }

    @Test
    @DisplayName("Should validate write action with missing content")
    void testValidateWriteMissingContent() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", "write");
        params.put("path", "test.txt");

        List<String, errors = fileTool.validateParams(params);

        assertThat(errors).isNotEmpty();
        assertThat(errors).anyMatch(e -> e.contains("content is required"));
    }

    @Test
    @DisplayName("Should validate edit action with missing pattern")
    void testValidateEditMissingPattern() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", "edit");
        params.put("path", "test.txt");
        params.put("content", "new content");
        params.put("replacement", "replacement");

        List<String> errors = fileTool.validateParams(params);

        assertThat(errors).isNotEmpty();
        assertThat(errors).anyMatch(e -> e.contains("pattern is required"));
    }

    @Test
    @DisplayName("Should validate edit action with missing replacement")
    void testValidateEditMissingReplacement() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", "edit");
        params.put("path", "test.txt");
        params.put("content", "new content");
        params.put("pattern", "old");

        List<String, errors = fileTool.validateParams(params);

        assertThat(errors).isNotEmpty();
        assertThat(errors).anyMatch(e -> e.contains("replacement is required"));
    }

    @Test
    @DisplayName("Should validate valid parameters")
    void testValidateValidParameters() {
        Map<String, Object> params = new HashMap<>();
        params.put("action", "read");
        params.put("path", "test.txt");

        List<String> errors = fileTool.validateParams(params);

        assertThat(errors).isEmpty();
    }

    @Nested
    @DisplayName("File Operations Tests")
    class FileOperationsTests {

        @Test
        @DisplayName("Should write file successfully")
        void testWriteFile() throws Exception {
            Path testFile = tempDir.resolve("test_write.txt");

            Map<String, Object> params = new HashMap<>();
            params.put("action", "write");
            params.put("path", "test_write.txt");
            params.put("content", "Hello, World!");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("File written successfully");
            assertThat(Files.exists(testFile)).isTrue();
            assertThat(Files.readString(testFile)).isEqualTo("Hello, World!");
        }

        @Test
        @DisplayName("Should read file successfully")
        void testReadFile() throws Exception {
            Path testFile = tempDir.resolve("test_read.txt");
            Files.writeString(testFile, "Content to read");

            Map<String, Object> params = new HashMap<>();
            params.put("action", "read");
            params.put("path", "test_read.txt");

            String result = fileTool.execute(params).block();

            assertThat(result).isEqualTo("Content to read");
        }

        @Test
        @DisplayName("Should read non-existent file with error")
        void testReadNonExistentFile() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "read");
            params.put("path", "nonexistent.txt");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("Error");
            assertThat(result).contains("does not exist");
        }

        @Test
        @DisplayName("Should read last N lines from file")
        void testReadLastNLines() throws Exception {
            Path testFile = tempDir.resolve("test_lines.txt");
            Files.writeString(testFile, "Line 1\nLine 2\nLine 3\nLine 4\nLine 5");

            Map<String, Object> params = new HashMap<>();
            params.put("action", "read");
            params.put("path", "test_lines.txt");
            params.put("lines", 2);

            String result = fileTool.execute(params).block();

            assertThat(result).contains("Line 4");
            assertThat(result).contains("Line 5");
            assertThat(result).doesNotContain("Line 1");
        }

        @Test
        @DisplayName("Should list directory successfully")
        void testListDirectory() throws Exception {
            Files.createFile(tempDir.resolve("file1.txt"));
            Files.createFile(tempDir.resolve("file2.txt"));
            Files.createDirectory(tempDir.resolve("subdir"));

            Map<String, Object> params = new HashMap<>();
            params.put("action", "list");
            params.put("path", ".");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("file1.txt");
            assertThat(result).contains("file2.txt");
            assertThat(result).contains("[DIR]");
        }

        @Test
        @DisplayName("Should list non-existent directory with error")
        void testListNonExistentDirectory() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "list");
            params.put("path", "nonexistent_dir");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("Error");
        }

        @Test
        @DisplayName("Should list file as error")
        void testListFileAsDirectory() throws Exception {
            Path testFile = tempDir.resolve("test.txt");
            Files.writeString(testFile, "content");

            Map<String, Object> params = new HashMap<>();
            params.put("action", "list");
            params.put("path", "test.txt");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("Error");
            assertThat(result).contains("not a directory");
        }

        @Test
        @DisplayName("Should delete file successfully")
        void testDeleteFile() throws Exception {
            Path testFile = tempDir.resolve("test_delete.txt");
            Files.writeString(testFile, "content to delete");

            Map<String, Object> params = new HashMap<>();
            params.put("action", "delete");
            params.put("path", "test_delete.txt");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("deleted successfully");
            assertThat(Files.exists(testFile)).isFalse();
        }

        @Test
        @DisplayName("Should delete non-existent file with error")
        void testDeleteNonExistentFile() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "delete");
            params.put("path", "nonexistent.txt");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("Error");
            assertThat(result).contains("does not exist");
        }

        @Test
        @DisplayName("Should edit file successfully")
        void testEditFile() throws Exception {
            Path testFile = tempDir.resolve("test_edit.txt");
            Files.writeString(testFile, "Hello World");

            Map<String, Object> params = new HashMap<>();
            params.put("action", "edit");
            params.put("path", "test_edit.txt");
            params.put("pattern", "World");
            params.put("replacement", "Universe");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("File edited successfully");
            assertThat(Files.readString(testFile)).isEqualTo("Hello Universe");
        }

        @Test
        @DisplayName("Should check file exists")
        void testCheckExists() throws Exception {
            Path testFile = tempDir.resolve("exists.txt");
            Files.writeString(testFile, "content");

            Map<String, Object> params = new HashMap<>();
            params.put("action", "exists");
            params.put("path", "exists.txt");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("Exists:");
            assertThat(result).contains("(file)");
        }

        @Test
        @DisplayName("Should check file does not exist")
        void testCheckNotExists() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "exists");
            params.put("path", "nonexistent.txt");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("Does not exist");
        }

        @Test
        @DisplayName("Should check directory exists")
        void testCheckDirectoryExists() throws Exception {
            Path testDir = tempDir.resolve("testdir");
            Files.createDirectory(testDir);

            Map<String, Object> params = new HashMap<>();
            params.put("action", "exists");
            params.put("path", "testdir");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("Exists:");
            assertThat(result).contains("(directory)");
        }

        @Test
        @DisplayName("Should edit with no matches")
        void testEditNoMatches() throws Exception {
            Path testFile = tempDir.resolve("test_no_match.txt");
            Files.writeString(testFile, "Hello World");

            Map<String, Object> params = new HashMap<>();
            params.put("action", "edit");
            params.put("path", "test_no_match.txt");
            params.put("pattern", "Goodbye");
            params.put("replacement", "Hello");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("No matches found");
        }
    }

    @Nested
    @DisplayName("Security Tests")
    class SecurityTests {

        @Test
        @DisplayName("Should reject path outside allowed directory")
        void testRejectPathOutsideAllowedDirectory() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "read");
            params.put("path", "/etc/passwd");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("Error");
            assertThat(result).contains("not allowed");
        }

        @Test
        @DisplayName("Should reject blocked path")
        void testRejectBlockedPath() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "read");
            params.put("path", "/sys/kernel");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("Error");
            assertThat(result).contains("not allowed");
        }

        @Test
        @DisplayName("Should resolve relative path correctly")
        void testResolveRelativePath() throws Exception {
            Path testFile = tempDir.resolve("subdir/test.txt");
            Files.createDirectories(testFile.getParent());
            Files.writeString(testFile, "content");

            Map<String, Object> params = new HashMap<>();
            params.put("action", "read");
            params.put("path", "subdir/test.txt");

            String result = fileTool.execute(params).block();

            assertThat(result).isEqualTo("content");
        }

        @Test
        @DisplayName("Should handle absolute path within workspace")
        void testAbsolutePathWithinWorkspace() throws Exception {
            Path testFile = tempDir.resolve("absolute_test.txt").toAbsolutePath();
            Files.writeString(testFile, "content");

            Map<String, Object> params = new HashMap<>();
            params.put("action", "read");
            params.put("path", "/absolute_test.txt");

            String result = fileTool.execute(params).block();

            assertThat(result).isEqualTo("content");
        }
    }

    @Nested
    @DisplayName("Edge Cases Tests")
    class EdgeCasesTests {

        @Test
        @DisplayName("Should handle empty content write")
        void testWriteEmptyContent() throws Exception {
            Path testFile = tempDir.resolve("empty.txt");

            Map<String, Object> params = new HashMap<>();
            params.put("action", "write");
            params.put("path", "empty.txt");
            params.put("content", "");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("File written successfully");
            assertThat(Files.readString(testFile)).isEmpty();
        }

        @Test
        @DisplayName("Should handle unknown action")
        void testUnknownAction() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "unknown");
            params.put("path", "test.txt");

            String result = fileTool.execute(params).block();

            assertThat(result).contains("Error");
            assertThat(result).contains("Unknown action");
        }

        @Test
        @DisplayName("Should handle null action parameter")
        void testNullActionParameter() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", null);
            params.put("path", "test.txt");

            List<String> errors = fileTool.validateParams(params);

            assertThat(errors).isNotEmpty();
        }

        @Test
        @DisplayName("Should handle null path parameter")
        void testNullPathParameter() {
            Map<String, Object> params = new HashMap<>();
            params.put("action", "read");
            params.put("path", null);

            List<String> errors = fileTool.validateParams(params);

            assertThat(errors).isNotEmpty();
        }
    }

    @AfterEach
    void tearDown() {
        // Cleanup is handled by @TempDir
    }
}
