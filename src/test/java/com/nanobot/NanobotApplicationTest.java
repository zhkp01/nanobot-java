package com.nanobot;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for NanobotApplication
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("NanobotApplication Integration Tests")
class NanobotApplicationTest {

    @Test
    @DisplayName("Should load application context successfully")
    void contextLoads() {
        // This test verifies that the Spring application context loads correctly
        // If it passes, all beans and configurations are properly set up
        assertThat(true).isTrue();
    }

    @Test
    @DisplayName("Should have default application properties")
    void shouldHaveDefaultProperties() {
        // Verify that default properties are loaded
        String appName = System.getProperty("spring.application.name");
        assertThat(appName).isNotNull();
    }
}
