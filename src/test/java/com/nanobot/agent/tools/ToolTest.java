package com.nanobot.agent.tools;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for Tool interface and Parameter
 */
@DisplayName("Tool Tests")
class ToolTest {

    @Test
    @DisplayName("Should get parameter details")
    void testParameterDetails() {
        Tool.Parameter param = new Tool.Parameter();

        param.setName("file_path");
        param.setType("string");
        param.setDescription("Path to the file");
        param.setRequired(true);
        param.setDefaultValue("./default.txt");
        param.setEnumValues(List.of(".txt", ".md", ".json"));
        param.setMin(0.0);
        param.setMax(100.0);
        param.setPattern("^[a-zA-Z0-9/_.-]+$");

        assertThat(param.getName()).isEqualTo("file_path");
        assertThat(param.getType()).isEqualTo("string");
        assertThat(param.getDescription()).isEqualTo("Path to the file");
        assertThat(param.isRequired()).isTrue();
        assertThat(param.getDefaultValue()).isEqualTo("./default.txt");
        assertThat(param.getEnumValues()).containsExactly(".txt", ".md", ".json");
        assertThat(param.getMin()).isEqualTo(0.0);
        assertThat(param.getMax()).isEqualTo(100.0);
        assertThat(param.getPattern()).isEqualTo("^[a-zA-Z0-9/_.-]+$");
    }

    @Test
    @DisplayName("Should handle parameter with null values")
    void testParameterWithNullValues() {
        Tool.Parameter param = new Tool.Parameter();

        assertThat(param.getName()).isNull();
        assertThat(param.getType()).isNull();
        assertThat(param.getDescription()).isNull();
        assertThat(param.getDefaultValue()).isNull();
        assertThat(param.getEnumValues()).isNull();
        assertThat(param.getMin()).isNull();
        assertThat(param.getMax()).isNull();
        assertThat(param.getPattern()).isNull();
        assertThat(param.isRequired()).isFalse();
    }

    @Test
    @DisplayName("Should create parameter with all fields")
    void testParameterWithAllFields() {
        List<String> enumValues = new ArrayList<>();
        enumValues.add("option1");
        enumValues.add("option2");

        Tool.Parameter param = new Tool.Parameter(
                "param_name",
                "integer",
                "Parameter description",
                true,
                10,
                enumValues,
                0.0,
                100.0,
                "^[0-9]+$"
        );

        assertThat(param.getName()).isEqualTo("param_name");
        assertThat(param.getType()).isEqualTo("integer");
        assertThat(param.getDescription()).isEqualTo("Parameter description");
        assertThat(param.isRequired()).isTrue();
        assertThat(param.getDefaultValue()).isEqualTo(10);
        assertThat(param.getEnumValues()).hasSize(2);
        assertThat(param.getMin()).isEqualTo(0.0);
        assertThat(param.getMax()).isEqualTo(100.0);
        assertThat(param.getPattern()).isEqualTo("^[0-9]+$");
    }

    @Test
    @DisplayName("Should implement Tool interface with mock tool")
    void testToolInterface() {
        Tool mockTool = new Tool() {
            @Override
            public String getName() {
                return "mock_tool";
            }

            @Override
            public String getDescription() {
                return "A mock tool for testing";
            }

            @Override
            public String getParameters() {
                return """
                        {
                            "type": "object",
                            "properties": {
                                "input": {"type": "string"}
                            }
                        }
                        """;
            }

            @Override
            public List<String> validateParams(Map<String, Object> parameters) {
                List<String> errors = new ArrayList<>();
                if (!parameters.containsKey("input")) {
                    errors.add("input is required");
                }
                return errors;
            }

            @Override
            public Mono<String> execute(Map<String, Object> parameters) {
                return Mono.just("Executed with: " + parameters.get("input"));
            }

            @Override
            public String getCategory() {
                return "mock";
            }
        };

        assertThat(mockTool.getName()).isEqualTo("mock_tool");
        assertThat(mockTool.getDescription()).isEqualTo("A mock tool for testing");
        assertThat(mockTool.isEnabled()).isTrue();
        assertThat(mockTool.getCategory()).isEqualTo("mock");
        assertThat(mockTool.getVersion()).isEqualTo("1.0.0");
    }

    @Test
    @DisplayName("Should validate tool parameters")
    void testValidateParameters() {
        Tool tool = new Tool() {
            @Override
            public String getName() {
                return "test_tool";
            }

            @Override
            public String getDescription() {
                return "Test tool";
            }

            @Override
            public String getParameters() {
                return "{}";
            }

            @Override
            public List<String> validateParams(Map<String, Object> parameters) {
                List<String> errors = new ArrayList<>();

                if (parameters == null) {
                    errors.add("Parameters cannot be null");
                    return errors;
                }

                if (!parameters.containsKey("required_param")) {
                    errors.add("required_param is missing");
                }

                Object value = parameters.get("required_param");
                if (value != null && value.toString().isEmpty()) {
                    errors.add("required_param cannot be empty");
                }

                return errors;
            }

            @Override
            public Mono<String> execute(Map<String, Object> parameters) {
                return Mono.just("OK");
            }
        };

        // Test with missing required parameter
        Map<String, Object> invalidParams = new HashMap<>();
        List<String> errors = tool.validateParams(invalidParams);
        assertThat(errors).isNotEmpty();
        assertThat(errors).contains("required_param is missing");

        // Test with empty required parameter
        Map<String, Object> emptyParams = new HashMap<>();
        emptyParams.put("required_param", "");
        errors = tool.validateParams(emptyParams);
        assertThat(errors).contains("required_param cannot be empty");

        // Test with valid parameters
        Map<String, Object> validParams = new HashMap<>();
        validParams.put("required_param", "value");
        errors = tool.validateParams(validParams);
        assertThat(errors).isEmpty();
    }

    @Test
    @DisplayName("Should handle tool with custom version")
    void testToolWithCustomVersion() {
        Tool tool = new Tool() {
            @Override
            public String getName() {
                return "custom_tool";
            }

            @Override
            public String getDescription() {
                return "Custom tool";
            }

            @Override
            public String getParameters() {
                return "{}";
            }

            @Override
            public List<String> validateParams(Map<String, Object> parameters) {
                return List.of();
            }

            @Override
            public Mono<String> execute(Map<String, Object> parameters) {
                return Mono.just("Result");
            }

            @Override
            public String getVersion() {
                return "2.5.0";
            }

            @Override
            public String getCategory() {
                return "custom";
            }
        };

        assertThat(tool.getVersion()).isEqualTo("2.5.0");
        assertThat(tool.getCategory()).isEqualTo("custom");
    }

    @Test
    @DisplayName("Should handle disabled tool")
    void testDisabledTool() {
        Tool disabledTool = new Tool() {
            @Override
            public String getName() {
                return "disabled_tool";
            }

            @Override
            public String getDescription() {
                return "Disabled tool";
            }

            @Override
            public String getParameters() {
                return "{}";
            }

            @Override
            public List<String> validateParams(Map<String, Object> parameters) {
                return List.of();
            }

            @Override
            public Mono<String> execute(Map<String, Object> parameters) {
                return Mono.just("Should not execute");
            }

            @Override
            public boolean isEnabled() {
                return false;
            }
        };

        assertThat(disabledTool.isEnabled()).isFalse();
    }

    @Test
    @DisplayName("Should handle tool parameter types")
    void testParameterTypes() {
        String[] types = {"string", "integer", "number", "boolean", "array", "object"};

        for (String type : types) {
            Tool.Parameter param = new Tool.Parameter();
            param.setType(type);

            assertThat(param.getType()).isEqualTo(type);
        }
    }

    @Test
    @DisplayName("Should handle parameter with enum values")
    void testParameterEnumValues() {
        List<String> options = List.of("low", "medium", "high");

        Tool.Parameter param = new Tool.Parameter();
        param.setName("priority");
        param.setType("string");
        param.setEnumValues(options);

        assertThat(param.getEnumValues()).hasSize(3);
        assertThat(param.getEnumValues()).containsExactly("low", "medium", "high");
    }

    @Test
    @DisplayName("Should handle parameter constraints")
    void testParameterConstraints() {
        Tool.Parameter param = new Tool.Parameter();
        param.setName("age");
        param.setType("integer");
        param.setMin(0.0);
        param.setMax(150.0);

        assertThat(param.getMin()).isEqualTo(0.0);
        assertThat(param.getMax()).isEqualTo(150.0);
    }

    @Test
    @DisplayName("Should handle parameter pattern")
    void testParameterPattern() {
        Tool.Parameter param = new Tool.Parameter();
        param.setName("email");
        param.setType("string");
        param.setPattern("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$");

        assertThat(param.getPattern()).isNotEmpty();
        assertThat(param.getPattern()).contains("@");
        assertThat(param.getPattern()).contains("\\.");
    }

    @Test
    @DisplayName("Should execute tool with parameters")
    void testToolExecution() throws Exception {
        Tool tool = new Tool() {
            @Override
            public String getName() {
                return "echo_tool";
            }

            @Override
            public String getDescription() {
                return "Echo tool";
            }

            @Override
            public String getParameters() {
                return """
                        {
                            "type": "object",
                            "properties": {
                                "message": {"type": "string"}
                            }
                        }
                        """;
            }

            @Override
            public List<String> validateParams(Map<String, Object> parameters) {
                return List.of();
            }

            @Override
            public Mono<String> execute(Map<String, Object> parameters) {
                return Mono.just("Echoed: " + parameters.get("message"));
            }
        };

        Map<String, Object> params = new HashMap<>();
        params.put("message", "Hello, World!");

        String result = tool.execute(params).block();

        assertThat(result).isEqualTo("Echoed: Hello, World!");
    }

    @Test
    @DisplayName("Should handle tool categories")
    void testToolCategories() {
        String[] categories = {"file", "shell", "web", "message", "cron", "general", "custom"};

        for (String category : categories) {
            final String cat = category;
            Tool tool = new Tool() {
                @Override
                public String getName() {
                    return cat + "_tool";
                }

                @Override
                public String getDescription() {
                    return cat + " tool";
                }

                @Override
                public String getParameters() {
                    return "{}";
                }

                @Override
                public List<String> validateParams(Map<String, Object> parameters) {
                    return List.of();
                }

                @Override
                public Mono<String> execute(Map<String, Object> parameters) {
                    return Mono.just("OK");
                }

                @Override
                public String getCategory() {
                    return cat;
                }
            };

            assertThat(tool.getCategory()).isEqualTo(category);
        }
    }

    @Test
    @DisplayName("Should handle null parameters in validation")
    void testNullParametersInValidation() {
        Tool tool = new Tool() {
            @Override
            public String getName() {
                return "test_tool";
            }

            @Override
            public String getDescription() {
                return "Test";
            }

            @Override
            public String getParameters() {
                return "{}";
            }

            @Override
            public List<String> validateParams(Map<String, Object> parameters) {
                if (parameters == null) {
                    return List.of("Parameters cannot be null");
                }
                return List.of();
            }

            @Override
            public Mono<String> execute(Map<String, Object> parameters) {
                return Mono.just("OK");
            }
        };

        List<String> errors = tool.validateParams(null);
        assertThat(errors).contains("Parameters cannot be null");
    }

    @Test
    @DisplayName("Should handle parameter with all null optional fields")
    void testParameterAllNullOptionalFields() {
        Tool.Parameter param = new Tool.Parameter(
                "name",
                "string",
                "description",
                false,
                null,
                null,
                null,
                null,
                null
        );

        assertThat(param.getName()).isEqualTo("name");
        assertThat(param.getType()).isEqualTo("string");
        assertThat(param.getDescription()).isEqualTo("description");
        assertThat(param.isRequired()).isFalse();
        assertThat(param.getDefaultValue()).isNull();
        assertThat(param.getEnumValues()).isNull();
        assertThat(param.getMin()).isNull();
        assertThat(param.getMax()).isNull();
        assertThat(param.getPattern()).isNull();
    }
}
