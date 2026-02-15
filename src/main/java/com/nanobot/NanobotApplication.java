package com.nanobot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Nanobot Application Entry Point
 * Multi-channel AI Agent Framework
 */
@SpringBootApplication
@EnableAsync
public class NanobotApplication {

    public static void main(String[] args) {
        SpringApplication.run(NanobotApplication.class, args);
    }
}
