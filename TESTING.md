# Nanobot Testing Guide

This document explains how to run tests and check code coverage for the Nanobot project.

## Prerequisites

- Java 21 or higher
- Maven 3.8 or higher

## Running Tests

### Run All Tests

```bash
mvn test
```

### Run Tests with Coverage Report

```bash
mvn clean test jacoco:report
```

### Run Specific Test Class

```bash
mvn test -Dtest=InboundMessageTest
```

### Run Tests in Specific Package

```bash
mvn test -Dtest=com.nanobot.bus.*
```

### Run with Test Profile

```bash
mvn test -Dspring.profiles.active=test
```

## Code Coverage

### View Coverage Report

After running tests with JaCoCo:

```bash
mvn clean test jacoco:report
```

The HTML coverage report will be generated at:
```
target/site/jacoco/index.html
```

Open this file in a browser to view the detailed coverage report.

### Coverage Goals

- **Line Coverage**: ≥ 80%
- **Branch Coverage**: ≥ 80%

Coverage is automatically checked during the build. If coverage is below the threshold, the build will fail.

### Coverage Configuration

JaCoCo is configured in `pom.xml` with the following settings:

```xml
<properties>
    <jacoco.line.coverage>0.80</jacoco.line.coverage>
    <jacoco.branch.coverage>0.80</jacoco.branch.coverage>
</properties>
```

## Test Structure

```
src/test/java/com/nanobot/
├── NanobotApplicationTest.java    # Integration test
├── bus/
│   ├── InboundMessageTest.java   # Inbound message tests
│   ├── OutboundMessageTest.java  # Outbound message tests
│   └── MessageBusTest.java      # Message bus tests
├── session/
│   └── SessionTest.java         # Session management tests
├── llm/
│   ├── ChatMessageTest.java      # Chat message tests
│   └── LLMResponseTest.java     # LLM response tests
├── cron/
│   └── CronJobTest.java         # Cron job tests
├── agent/tools/
│   └── ToolTest.java            # Tool interface tests
├── skills/
│   └── SkillTest.java           # Skill system tests
└── channels/
    └── ChannelTest.java         # Channel interface tests
```

## Test Profiles

### Test Profile (`application-test.yml`)

The test profile is configured with:
- Disabled web server
- Mock LLM API key
- Disabled external channels
- Test workspace paths
- Disabled shell tools for safety

### Production Profile (`application-prod.yml`)

For production testing:
```bash
mvn test -Dspring.profiles.active=prod
```

## Continuous Integration

### GitHub Actions (if configured)

```yaml
- name: Run Tests
  run: mvn test

- name: Generate Coverage Report
  run: mvn jacoco:report

- name: Check Coverage
  run: mvn jacoco:check
```

### Jenkins Pipeline (if configured)

```groovy
stage('Test') {
    steps {
        sh 'mvn test'
    }
}

stage('Coverage') {
    steps {
        sh 'mvn jacoco:report jacoco:check'
        publishHTML(target: [
            reportDir: 'target/site/jacoco',
            reportFiles: 'index.html',
            reportName: 'JaCoCo Coverage Report'
        ])
    }
}
```

## Debugging Tests

### Run Tests in Debug Mode

```bash
mvn test -Dmaven.surefire.debug
```

### Run Specific Test in Debug Mode

```bash
mvn test -Dtest=MessageBusTest -Dmaven.surefire.debug
```

### Run Tests with More Verbose Output

```bash
mvn test -X
```

## Test Best Practices

1. **Use Descriptive Test Names**
   ```java
   @Test
   @DisplayName("Should publish inbound message successfully")
   void testPublishInboundMessage() { }
   ```

2. **Use Assertions Library (AssertJ)**
   ```java
   assertThat(message).isNotNull();
   assertThat(message.getContent()).isEqualTo("Hello");
   ```

3. **Group Related Tests with @Nested**
   ```java
   @Nested
   @DisplayName("Error Handling Tests")
   class ErrorHandlingTests { }
   ```

4. **Test Edge Cases**
   - Null values
   - Empty strings
   - Very large inputs
   - Concurrent access

5. **Mock External Dependencies**
   ```java
   @Mock
   private LLMProvider llmProvider;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }
   ```

## Improving Coverage

### Identify Uncovered Code

1. Run coverage report:
   ```bash
   mvn clean test jacoco:report
   ```

2. Open `target/site/jacoco/index.html`

3. Navigate to packages and classes with low coverage

4. Add tests for uncovered branches and lines

### Common Coverage Issues

1. **Complex Conditionals**: Break down into smaller testable methods
2. **Exception Handling**: Add tests for both success and failure paths
3. **Default Switch Cases**: Ensure all enum values are tested
4. **Empty Collections**: Test with empty inputs
5. **Null Checks**: Test with null inputs where applicable

## Coverage Tips

| Scenario | Test It |
|----------|----------|
| Public API methods | Always |
| Error conditions | Yes |
| Null inputs | If applicable |
| Empty inputs | Always |
| Boundary values | Yes |
| Concurrent access | For shared state |
| Integration points | With mocking |

## Troubleshooting

### Tests Failing Due to Missing Environment Variables

Set test variables in `application-test.yml`:
```yaml
nanobot:
  llm:
    apiKey: test-api-key
```

### Slow Tests

- Use `@RepeatedTest` for flaky tests
- Mock external dependencies
- Use in-memory databases for tests
- Reduce test data size

### Coverage Not Being Generated

Ensure JaCoCo agent is prepared:
```bash
mvn clean test jacoco:report
```

Check that `target/jacoco.exec` exists after running tests.

## Resources

- [JaCoCo Documentation](https://www.jacoco.org/jacoco/trunk/doc/)
- [JUnit 5 User Guide](https://junit.org/junit5/docs/current/user-guide/)
- [AssertJ Assertions](https://assertj.github.io/doc/)
- [Mockito Documentation](https://javadoc.io/doc/org.mockito/mockito-core/latest/org/mockito/Mockito.html)
