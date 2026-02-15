package com.nanobot.skills;

import com.nanobot.bus.InboundMessage;
import com.nanobot.bus.OutboundMessage;
import com.nanobot.session.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for Skill interface and related classes
 */
@DisplayName("Skill Tests")
class SkillTest {

    private Session testSession;
    private InboundMessage testMessage;

    @BeforeEach
    void setUp() {
        testSession = new Session("test-session");
        testMessage = InboundMessage.create("telegram", "user123", "chat456", "Hello");
    }

    @Test
    @DisplayName("Should create skill requirements with defaults")
    void testSkillRequirementsDefaults() {
        Skill.SkillRequirements requirements = new Skill.SkillRequirements();

        assertThat(requirements.requiredTools()).isEmpty();
        assertThat(requirements.requiredPermissions()).isEmpty();
        assertThat(requirements.requiresFileAccess()).isFalse();
        assertThat(requirements.requiresShellAccess()).isFalse();
        assertThat(requirements.requiresWebAccess()).isFalse();
    }

    @Test
    @DisplayName("Should create skill requirements with values")
    void testSkillRequirementsWithValues() {
        Set<String> tools = Set.of("file", "web");
        Set<String> permissions = Set.of("read", "write");

        Skill.SkillRequirements requirements = new Skill.SkillRequirements(
                tools,
                permissions,
                true,
                false,
                true
        );

        assertThat(requirements.requiredTools()).isEqualTo(tools);
        assertThat(requirements.requiredPermissions()).isEqualTo(permissions);
        assertThat(requirements.requiresFileAccess()).isTrue();
        assertThat(requirements.requiresShellAccess()).isFalse();
        assertThat(requirements.requiresWebAccess()).isTrue();
    }

    @Test
    @DisplayName("Should create skill result success")
    void testSkillResultSuccess() {
        Skill.SkillResult result = Skill.SkillResult.success("Operation completed");

        assertThat(result.success()).isTrue();
        assertThat(result.message()).isEqualTo("Operation completed");
        assertThat(result.data()).isEmpty();
    }

    @Test
    @DisplayName("Should create skill result error")
    void testSkillResultError() {
        Skill.SkillResult result = Skill.SkillResult.error("Operation failed");

        assertThat(result.success()).isFalse();
        assertThat(result.message()).isEqualTo("Operation failed");
        assertThat(result.data()).isEmpty();
    }

    @Test
    @DisplayName("Should create skill result with data")
    void testSkillResultWithData() {
        Map<String, Object> data = Map.of("key", "value", "count", 42);

        Skill.SkillResult result = new Skill.SkillResult(
                true,
                "Completed",
                data
        );

        assertThat(result.success()).isTrue();
        assertThat(result.message()).isEqualTo("Completed");
        assertThat(result.data()).containsEntry("key", "value");
        assertThat(result.data()).containsEntry("count", 42);
    }

    @Test
    @DisplayName("Should implement skill interface")
    void testSkillInterface() {
        Skill mockSkill = new Skill() {
            @Override
            public String getName() {
                return "mock_skill";
            }

            @Override
            public String getDescription() {
                return "A mock skill";
            }

            @Override
            public String getVersion() {
                return "1.0.0";
            }

            @Override
            public String getAuthor() {
                return "Test Author";
            }

            @Override
            public boolean isEnabled() {
                return true;
            }

            @Override
            public Mono<OutboundMessage> execute(Session session,
                                              InboundMessage message,
                                              Map<String, Object> parameters) {
                return Mono.just(OutboundMessage.text(
                        message.getChannel(),
                        message.getChatId(),
                        "Mock response"
                ));
            }

            @Override
            public String getTriggerPattern() {
                return "mock";
            }
        };

        assertThat(mockSkill.getName()).isEqualTo("mock_skill");
        assertThat(mockSkill.getDescription()).isEqualTo("A mock skill");
        assertThat(mockSkill.getVersion()).isEqualTo("1.0.0");
        assertThat(mockSkill.getAuthor()).isEqualTo("Test Author");
        assertThat(mockSkill.isEnabled()).isTrue();
        assertThat(mockSkill.getTriggerPattern()).isEqualTo("mock");
    }

    @Test
    @DisplayName("Should check if skill should handle message")
    void testShouldHandleMessage() {
        Skill greetingSkill = new Skill() {
            @Override
            public String getName() {
                return "greeting";
            }

            @Override
            public String getDescription() {
                return "Greeting skill";
            }

            @Override
            public String getVersion() {
                return "1.0.0";
            }

            @Override
            public String getAuthor() {
                return "Test";
            }

            @Override
            public boolean isEnabled() {
                return true;
            }

            @Override
            public Mono<OutboundMessage> execute(Session session,
                                              InboundMessage message,
                                              Map<String, Object> parameters) {
                return Mono.just(OutboundMessage.text(
                        message.getChannel(),
                        message.getChatId(),
                        "Hello!"
                ));
            }

            @Override
            public String getTriggerPattern() {
                return "hello|hi|hey";
            }
        };

        InboundMessage greetingMsg = InboundMessage.create("telegram", "user", "chat", "hello there");
        InboundMessage nonGreetingMsg = InboundMessage.create("telegram", "user", "chat", "goodbye");

        assertThat(greetingSkill.shouldHandle(greetingMsg)).isTrue();
        assertThat(greetingSkill.shouldHandle(nonGreetingMsg)).isFalse();
    }

    @Test
    @DisplayName("Should not handle message when skill is disabled")
    void testDisabledSkillDoesNotHandle() {
        Skill disabledSkill = new Skill() {
            @Override
            public String getName() {
                return "disabled";
            }

            @Override
            public String getDescription() {
                return "Disabled skill";
            }

            @Override
            public String getVersion() {
                return "1.0.0";
            }

            @Override
            public String getAuthor() {
                return "Test";
            }

            @Override
            public boolean isEnabled() {
                return false;
            }

            @Override
            public Mono<OutboundMessage> execute(Session session,
                                              InboundMessage message,
                                              Map<String, Object> parameters) {
                return Mono.just(OutboundMessage.text(
                        message.getChannel(),
                        message.getChatId(),
                        "Disabled"
                ));
            }

            @Override
            public String getTriggerPattern() {
                return "test";
            }
        };

        InboundMessage msg = InboundMessage.create("telegram", "user", "chat", "test message");

        assertThat(disabledSkill.shouldHandle(msg)).isFalse();
    }

    @Test
    @DisplayName("Should handle message with no trigger pattern")
    void testNoTriggerPattern() {
        Skill noPatternSkill = new Skill() {
            @Override
            public String getName() {
                return "no_pattern";
            }

            @Override
            public String getDescription() {
                return "No pattern skill";
            }

            @Override
            public String getVersion() {
                return "1.0.0";
            }

            @Override
            public String getAuthor() {
                return "Test";
            }

            @Override
            public boolean isEnabled() {
                return true;
            }

            @Override
            public Mono<OutboundMessage> execute(Session session,
                                              InboundMessage message,
                                              Map<String, Object> parameters) {
                return Mono.just(OutboundMessage.text(
                        message.getChannel(),
                        message.getChatId(),
                        "Response"
                ));
            }

            @Override
            public String getTriggerPattern() {
                return null;
            }
        };

        InboundMessage msg = InboundMessage.create("telegram", "user", "chat", "any message");

        assertThat(noPatternSkill.shouldHandle(msg)).isFalse();
    }

    @Test
    @DisplayName("Should handle skill metadata")
    void testSkillMetadata() {
        Skill skillWithMetadata = new Skill() {
            @Override
            public String getName() {
                return "meta_skill";
            }

            @Override
            public String getDescription() {
                return "Skill with metadata";
            }

            @Override
            public String getVersion() {
                return "1.0.0";
            }

            @Override
            public String getAuthor() {
                return "Test";
            }

            @Override
            public boolean isEnabled() {
                return true;
            }

            @Override
            public Mono<OutboundMessage> execute(Session session,
                                              InboundMessage message,
                                              Map<String, Object> parameters) {
                return Mono.just(OutboundMessage.text(
                        message.getChannel(),
                        message.getChatId(),
                        "Response"
                ));
            }

            @Override
            public String getTriggerPattern() {
                return "meta";
            }

            @Override
            public Map<String, Object> getMetadata() {
                return Map.of("priority", "high", "timeout", 30);
            }
        };

        Map<String, Object> metadata = skillWithMetadata.getMetadata();

        assertThat(metadata).isNotNull();
        assertThat(metadata).containsEntry("priority", "high");
        assertThat(metadata).containsEntry("timeout", 30);
    }

    @Test
    @DisplayName("Should get skill requirements")
    void testGetRequirements() {
        Skill skillWithRequirements = new Skill() {
            @Override
            public String getName() {
                return "req_skill";
            }

            @Override
            public String getDescription() {
                return "Skill with requirements";
            }

            @Override
            public String getVersion() {
                return "1.0.0";
            }

            @Override
            public String getAuthor() {
                return "Test";
            }

            @Override
            public boolean isEnabled() {
                return true;
            }

            @Override
            public Mono<OutboundMessage> execute(Session session,
                                              InboundMessage message,
                                              Map<String, Object> parameters) {
                return Mono.just(OutboundMessage.text(
                        message.getChannel(),
                        message.getChatId(),
                        "Response"
                ));
            }

            @Override
            public String getTriggerPattern() {
                return "req";
            }

            @Override
            public Skill.SkillRequirements getRequirements() {
                return new Skill.SkillRequirements(
                        Set.of("file", "shell"),
                        Set.of("read"),
                        true,
                        true,
                        false
                );
            }
        };

        Skill.SkillRequirements requirements = skillWithRequirements.getRequirements();

        assertThat(requirements.requiredTools()).contains("file");
        assertThat(requirements.requiredPermissions()).contains("read");
        assertThat(requirements.requiresFileAccess()).isTrue();
        assertThat(requirements.requiresShellAccess()).isTrue();
        assertThat(requirements.requiresWebAccess()).isFalse();
    }

    @Nested
    @DisplayName("Execution Tests")
    class ExecutionTests {

        @Test
        @DisplayName("Should execute skill with parameters")
        void testExecuteWithParameters() {
            Skill skill = new Skill() {
                @Override
                public String getName() {
                    return "echo";
                }

                @Override
                public String getDescription() {
                    return "Echo skill";
                }

                @Override
                public String getVersion() {
                    return "1.0.0";
                }

                @Override
                public String getAuthor() {
                    return "Test";
                }

                @Override
                public boolean isEnabled() {
                    return true;
                }

                @Override
                public Mono<OutboundMessage> execute(Session session,
                                                  InboundMessage message,
                                                  Map<String, Object> parameters) {
                    String text = (String) parameters.getOrDefault("text", "default");
                    return Mono.just(OutboundMessage.text(
                            message.getChannel(),
                            message.getChatId(),
                            "Echo: " + text
                    ));
                }

                @Override
                public String getTriggerPattern() {
                    return "echo";
                }
            };

            Map<String, Object> params = new HashMap<>();
            params.put("text", "Hello!");

            OutboundMessage result = skill.execute(testSession, testMessage, params).block();

            assertThat(result.getContent()).isEqualTo("Echo: Hello!");
        }

        @Test
        @DisplayName("Should execute skill without parameters")
        void testExecuteWithoutParameters() {
            Skill skill = new Skill() {
                @Override
                public String getName() {
                    return "simple";
                }

                @Override
                public String getDescription() {
                    return "Simple skill";
                }

                @Override
                public String getVersion() {
                    return "1.0.0";
                }

                @Override
                public String getAuthor() {
                    return "Test";
                }

                @Override
                public boolean isEnabled() {
                    return true;
                }

                @Override
                public Mono<OutboundMessage> execute(Session session,
                                                  InboundMessage message,
                                                  Map<String, Object> parameters) {
                    return Mono.just(OutboundMessage.text(
                            message.getChannel(),
                            message.getChatId(),
                            "Simple response"
                    ));
                }

                @Override
                public String getTriggerPattern() {
                    return "simple";
                }
            };

            OutboundMessage result = skill.execute(testSession, testMessage, Map.of()).block();

            assertThat(result.getContent()).isEqualTo("Simple response");
        }
    }

    @Test
    @DisplayName("Should handle different skill versions")
    void testDifferentVersions() {
        String[] versions = {"1.0.0", "2.1.3", "0.5.0-beta", "3.0.0-rc1"};

        for (String version : versions) {
            final String ver = version;
            Skill skill = new Skill() {
                @Override
                public String getName() {
                    return "skill_v" + ver;
                }

                @Override
                public String getDescription() {
                    return "Skill " + ver;
                }

                @Override
                public String getVersion() {
                    return ver;
                }

                @Override
                public String getAuthor() {
                    return "Test";
                }

                @Override
                public boolean isEnabled() {
                    return true;
                }

                @Override
                public Mono<OutboundMessage> execute(Session session,
                                                  InboundMessage message,
                                                  Map<String, Object> parameters) {
                    return Mono.just(OutboundMessage.text(
                            message.getChannel(),
                            message.getChatId(),
                            "Response"
                    ));
                }

                @Override
                public String getTriggerPattern() {
                    return "test";
                }
            };

            assertThat(skill.getVersion()).isEqualTo(version);
        }
    }

    @Test
    @DisplayName("Should handle case-insensitive trigger pattern matching")
    void testCaseInsensitiveTriggerPattern() {
        Skill caseSkill = new Skill() {
            @Override
            public String getName() {
                return "case";
            }

            @Override
            public String getDescription() {
                return "Case test";
            }

            @Override
            public String getVersion() {
                return "1.0.0";
            }

            @Override
            public String getAuthor() {
                return "Test";
            }

            @Override
            public boolean isEnabled() {
                return true;
            }

            @Override
            public Mono<OutboundMessage> execute(Session session,
                                              InboundMessage message,
                                              Map<String, Object> parameters) {
                return Mono.just(OutboundMessage.text(
                        message.getChannel(),
                        message.getChatId(),
                        "Response"
                ));
            }

            @Override
            public String getTriggerPattern() {
                return "HELLO";
            }
        };

        InboundMessage lowerMsg = InboundMessage.create("telegram", "user", "chat", "hello");
        InboundMessage upperMsg = InboundMessage.create("telegram", "user", "chat", "HELLO");
        InboundMessage mixedMsg = InboundMessage.create("telegram", "user", "chat", "HeLLo");

        assertThat(caseSkill.shouldHandle(lowerMsg)).isTrue();
        assertThat(caseSkill.shouldHandle(upperMsg)).isTrue();
        assertThat(caseSkill.shouldHandle(mixedMsg)).isTrue();
    }

    @Test
    @DisplayName("Should handle empty trigger pattern")
    void testEmptyTriggerPattern() {
        Skill emptyPatternSkill = new Skill() {
            @Override
            public String getName() {
                return "empty";
            }

            @Override
            public String getDescription() {
                return "Empty pattern";
            }

            @Override
            public String getVersion() {
                return "1.0.0";
            }

            @Override
            public String getAuthor() {
                return "Test";
            }

            @Override
            public boolean isEnabled() {
                return true;
            }

            @Override
            public Mono<OutboundMessage> execute(Session session,
                                              InboundMessage message,
                                              Map<String, Object> parameters) {
                return Mono.just(OutboundMessage.text(
                        message.getChannel(),
                        message.getChatId(),
                        "Response"
                ));
            }

            @Override
            public String getTriggerPattern() {
                return "";
            }
        };

        InboundMessage msg = InboundMessage.create("telegram", "user", "chat", "test");

        assertThat(emptyPatternSkill.shouldHandle(msg)).isFalse();
    }
}
