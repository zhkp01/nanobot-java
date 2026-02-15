package com.nanobot.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Main configuration properties for Nanobot
 */
@Data
@Component
@ConfigurationProperties(prefix = "nanobot")
public class NanobotProperties {

    /**
     * Agent configuration
     */
    private Agent agent = new Agent();

    /**
     * LLM provider configuration
     */
    private Llm llm = new Llm();

    /**
     * Channels configuration
     */
    private Channels channels = new Channels();

    /**
     * Tools configuration
     */
    private Tools tools = new Tools();

    /**
     * Session configuration
     */
    private Session session = new Session();

    /**
     * Workspace configuration
     */
    private Workspace workspace = new Workspace();

    @Data
    public static class Agent {
        /**
         * Agent name
         */
        private String name = "Nanobot";

        /**
         * System prompt
         */
        private String systemPrompt = "You are a helpful AI assistant.";

        /**
         * Maximum number of turns per conversation
         */
        private int maxTurns = 10;

        /**
         * Maximum tokens per response
         */
        private int maxTokens = 2048;

        /**
         * Temperature for LLM (0.0 - 2.0)
         */
        private double temperature = 0.7;

        /**
         * Enable memory
         */
        private boolean memoryEnabled = true;

        /**
         * Enable skills
         */
        private boolean skillsEnabled = true;

        /**
         * Skills directory path
         */
        private String skillsDir = "./skills";
    }

    @Data
    public static class Llm {
        /**
         * Default provider (openai, anthropic, mistral, deepseek)
         */
        private String defaultProvider = "openai";

        /**
         * Default model
         */
        private String defaultModel = "gpt-4";

        /**
         * API key
         */
        private String apiKey;

        /**
         * Base URL for custom endpoints
         */
        private String baseUrl;

        /**
         * Timeout in seconds
         */
        private int timeout = 120;

        /**
         * Enable tool calling
         */
        private boolean toolCallingEnabled = true;
    }

    @Data
    public static class Channels {
        private Telegram telegram = new Telegram();
        private Discord discord = new Discord();
        private Slack slack = new Slack();
        private Feishu feishu = new Feishu();

        @Data
        public static class Telegram {
            /**
             * Enable Telegram channel
             */
            private boolean enabled = false;

            /**
             * Bot token
             */
            private String token;

            /**
             * Allowed user IDs (comma separated)
             */
            private String allowedUsers;

            /**
             * Allowed chat IDs (comma separated)
             */
            private String allowedChats;
        }

        @Data
        public static class Discord {
            /**
             * Enable Discord channel
             */
            private boolean enabled = false;

            /**
             * Bot token
             */
            private String token;

            /**
             * Allowed guild IDs (comma separated)
             */
            private String allowedGuilds;

            /**
             * Allowed channel IDs (comma separated)
             */
            private String allowedChannels;
        }

        @Data
        public static class Slack {
            /**
             * Enable Slack channel
             */
            private boolean enabled = false;

            /**
             * Bot token (xoxb-...)
             */
            private String botToken;

            /**
             * App-level token (xapp-...)
             */
            private String appToken;

            /**
             * Allowed team IDs (comma separated)
             */
            private String allowedTeams;
        }

        @Data
        public static class Feishu {
            /**
             * Enable Feishu/Lark channel
             */
            private boolean enabled = false;

            /**
             * App ID
             */
            private String appId;

            /**
             * App Secret
             */
            private String appSecret;

            /**
             * Encrypt key
             */
            private String encryptKey;

            /**
             * Verification token
             */
            private String verificationToken;

            /**
             * Event URL (for callback)
             */
            private String eventUrl;
        }
    }

    @Data
    public static class Tools {
        /**
         * Enable file tools
         */
        private boolean fileEnabled = true;

        /**
         * Enable shell tools
         */
        private boolean shellEnabled = true;

        /**
         * Enable web tools
         */
        private boolean webEnabled = true;

        /**
         * Enable message tools
         */
        private boolean messageEnabled = true;

        /**
         * Enable cron tools
         */
        private boolean cronEnabled = true;

        /**
         * Shell command timeout in seconds
         */
        private int shellTimeout = 30;

        /**
         * Shell allowed commands (regex)
         */
        private String shellAllowedCommands = ".*";

        /**
         * Shell blocked commands (regex)
         */
        private String shellBlockedCommands = "(rm -rf|format|mkfs)";

        /**
         * Workspace root path
         */
        private String workspacePath = "./workspace";

        /**
         * File allowed paths (comma separated)
         */
        private String fileAllowedPaths = "./workspace";

        /**
         * File blocked paths (comma separated)
         */
        private String fileBlockedPaths = "/etc,/sys,/proc,/root,/home";
    }

    @Data
    public static class Session {
        /**
         * Session timeout in minutes
         */
        private int timeout = 60;

        /**
         * Maximum sessions
         */
        private int maxSessions = 1000;

        /**
         * Session storage path
         */
        private String storagePath = "./data/sessions";

        /**
         * Enable session persistence
         */
        private boolean persistenceEnabled = true;
    }

    @Data
    public static class Workspace {
        /**
         * Workspace path
         */
        private String path = "./workspace";

        /**
         * Memory file name
         */
        private String memoryFile = "MEMORY.md";

        /**
         * History file name
         */
        private String historyFile = "HISTORY.md";

        /**
         * Auto-save interval in seconds
         */
        private int autoSaveInterval = 60;
    }
}
