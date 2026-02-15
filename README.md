# Nanobot Java SpringBoot 迁移计划

## 背景

将 Python nanobot AI Agent 框架迁移到 Java SpringBoot，以满足企业级部署需求。原项目是一个支持多渠道（Telegram、WhatsApp、Discord、飞书等）的 AI 助手框架，具有工具系统、会话管理、记忆整合等核心功能。

**技术栈选择**：
- 框架: Spring Boot 3.x + Spring WebFlux
- LLM集成: LangChain4j
- 响应式编程: Project Reactor (Flux/Mono)
- 渠道实现: 各平台专用客户端库
- 配置: Spring @ConfigurationProperties
- 构建工具: Maven

---

## 项目结构

```
nanobot-java/
├── src/main/java/com/nanobot/
│   ├── NanobotApplication.java          # 启动类
│   ├── config/                         # 配置类
│   │   ├── NanobotProperties.java      # @ConfigurationProperties
│   │   ├── AgentConfig.java            # Agent配置
│   │   ├── LLMConfig.java              # LLM提供商配置
│   │   └── WebFluxConfig.java         # WebFlux配置
│   ├── agent/                          # Agent核心逻辑
│   │   ├── AgentLoop.java              # 核心处理循环
│   │   ├── ContextBuilder.java         # 提示词构建
│   │   ├── ToolRegistry.java           # 工具注册表
│   │   └── SubagentManager.java        # 子代理管理
│   ├── agent/tools/                     # 工具实现
│   │   ├── Tool.java                   # 工具接口
│   │   ├── FileTool.java               # 文件操作工具
│   │   ├── ShellTool.java              # Shell执行工具
│   │   ├── WebTool.java               # Web工具（搜索/抓取）
│   │   ├── MessageTool.java            # 消息发送工具
│   │   └── CronTool.java              # 定时任务工具
│   ├── channels/                       # 渠道适配器
│   │   ├── Channel.java               # 渠道接口
│   │   ├── ChannelManager.java         # 渠道管理器
│   │   ├── telegram/                  # Telegram渠道
│   │   ├── discord/                   # Discord渠道
│   │   ├── slack/                     # Slack渠道
│   │   ├── whatsapp/                  # WhatsApp渠道
│   │   └── feishu/                    # 飞书渠道
│   ├── bus/                            # 消息总线
│   │   ├── MessageBus.java             # 响应式消息总线
│   │   ├── InboundMessage.java         # 入站消息
│   │   └── OutboundMessage.java        # 出站消息
│   ├── session/                        # 会话管理
│   │   ├── SessionManager.java         # 会话管理器
│   │   ├── Session.java                # 会话实体
│   │   └── MemoryStore.java           # 记忆存储
│   ├── llm/                            # LLM集成
│   │   ├── LLMProvider.java            # LLM提供商接口
│   │   ├── LangChain4jProvider.java    # LangChain4j实现
│   │   └── ProviderRegistry.java       # 提供商注册表
│   ├── cron/                           # 定时任务
│   │   ├── CronService.java            # Cron服务
│   │   └── CronJob.java               # 任务实体
│   └── skills/                         # 技能系统
│       ├── SkillLoader.java             # 技能加载器
│       └── Skill.java                  # 技能接口
├── src/main/resources/
│   ├── application.yml                  # 主配置文件
│   └── logback-spring.xml             # 日志配置
└── pom.xml                            # Maven依赖
```

---

## 核心组件设计

### 1. 消息总线 (MessageBus)

使用 Project Reactor 的 `Sinks.Many` 实现响应式消息总线：

```java
@Service
public class MessageBus {
    private final Sinks.Many<InboundMessage> inboundSink =
        Sinks.many().multicast().onBackpressureBuffer();
    private final Sinks.Many<OutboundMessage> outboundSink =
        Sinks.many().multicast().onBackpressureBuffer();

    public void publishInbound(InboundMessage message) {
        inboundSink.tryEmitNext(message);
    }

    public Flux<InboundMessage> inboundMessages() {
        return inboundSink.asFlux();
    }

    public void publishOutbound(OutboundMessage message) {
        outboundSink.tryEmitNext(message);
    }

    public Flux<OutboundMessage> outboundMessages() {
        return outboundSink.asFlux();
    }
}
```

### 2. 工具系统 (Tool)

定义工具接口和注册表：

```java
public interface Tool {
    String getName();
    String getDescription();
    String getParameters(); // JSON Schema
    Mono<String> execute(Map<String, Object> parameters);
    List<String> validateParams(Map<String, Object> parameters);
}

@Component
public class ToolRegistry {
    private final Map<String, Tool> tools = new ConcurrentHashMap<>();

    @PostConstruct
    public void registerDefaultTools() {
        // 注册默认工具
    }

    public Mono<String> execute(String name, Map<String, Object> params) {
        // 执行工具
    }
}
```

### 3. LLM提供商 (LLMProvider)

使用 LangChain4j 统一接口：

```java
public interface LLMProvider {
    Mono<LLMResponse> chat(List<ChatMessage> messages,
                           List<ToolSpecification> tools,
                           String model,
                           int maxTokens,
                           double temperature);
}

@Service
public class LangChain4jProvider implements LLMProvider {
    private final ChatLanguageModel chatModel;

    public Mono<LLMResponse> chat(List<ChatMessage> messages, ...) {
        return Mono.fromCallable(() -> {
            // LangChain4j 调用
        }).subscribeOn(Schedulers.boundedElastic());
    }
}
```

### 4. 渠道适配器 (Channel)

渠道接口定义：

```java
public interface Channel {
    String getName();
    Mono<Void> start();
    Mono<Void> stop();
    Mono<Void> send(OutboundMessage message);
    boolean isRunning();
    boolean isAllowed(String senderId);
}
```

**Telegram 渠道** (使用 `telegrambots` 库):

```java
@Component
@ConditionalOnProperty(prefix = "nanobot.channels.telegram", name = "enabled", havingValue = "true")
public class TelegramChannel implements Channel {
    private final TelegramLongPollingBot bot;

    @Override
    public Mono<Void> start() {
        return Mono.fromRunnable(() -> {
            // 启动 Telegram bot
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }
}
```

### 5. AgentLoop (核心处理循环)

响应式Agent处理循环：

```java
@Service
public class AgentLoop {
    private final MessageBus messageBus;
    private final LLMProvider llmProvider;
    private final ToolRegistry toolRegistry;
    private final SessionManager sessionManager;

    @PostConstruct
    public void start() {
        messageBus.inboundMessages()
            .flatMap(this::processMessage)
            .flatMap(messageBus::publishOutbound)
            .onErrorResume(e -> handleProcessingError(e))
            .subscribe();
    }

    private Mono<OutboundMessage> processMessage(InboundMessage inbound) {
        return Mono.fromCallable(() -> {
            // 获取会话
            // 构建上下文
            // 调用LLM
            // 执行工具
        }).subscribeOn(Schedulers.boundedElastic());
    }
}
```

---

## 实施步骤

### 阶段1: 基础架构搭建 (第1-2周)

1. **项目初始化**
   - 创建 Spring Boot 项目骨架
   - 配置 Maven 依赖 (Spring Boot Starter WebFlux, LangChain4j, Lombok)
   - 创建基本目录结构

2. **配置系统**
   - 实现 `NanobotProperties` (@ConfigurationProperties)
   - 配置文件迁移 (YAML格式)
   - 环境变量支持

3. **消息总线**
   - 实现 `MessageBus` (响应式队列)
   - 定义 `InboundMessage` 和 `OutboundMessage` 数据类

4. **工具系统基础**
   - 定义 `Tool` 接口
   - 实现 `ToolRegistry`
   - 参数验证框架

### 阶段2: LLM集成 (第3-4周)

1. **LangChain4j 集成**
   - 配置 LangChain4j 提供商
   - 实现 `LLMProvider` 接口
   - 支持工具调用 (Tool Calling)

2. **提供商注册表**
   - 实现提供商自动发现和路由
   - 支持的提供商: Anthropic, OpenAI, DeepSeek, OpenRouter等

3. **上下文构建**
   - 实现 `ContextBuilder`
   - 系统提示词生成
   - 记忆和技能整合

### 阶段3: 工具实现 (第5-6周)

1. **文件工具**
   - ReadFile, WriteFile, EditFile, ListDir
   - 路径安全检查
   - 工作区限制

2. **Shell工具**
   - 命令执行和超时控制
   - 安全防护（危险命令过滤）

3. **Web工具**
   - WebSearch (Brave API)
   - WebFetch (HTML解析)

4. **其他工具**
   - MessageTool (消息发送)
   - CronTool (定时任务)

### 阶段4: 渠道适配器 (第7-10周)

1. **Telegram 渠道**
   - 集成 `telegrambots` 库
   - 长轮询模式
   - 命令处理

2. **Discord 渠道**
   - 集成 JDA (Java Discord API)
   - Gateway WebSocket 连接
   - 心跳和重连

3. **Slack 渠道**
   - 集成 `bolt-socket-mode` 库
   - Socket Mode 连接

4. **其他渠道**
   - WhatsApp (Baileys bridge)
   - 飞书 (lark-oapi-java)
   - 钉钉

### 阶段5: 会话和记忆 (第11-12周)

1. **会话管理**
   - Session 数据类
   - SessionManager (内存+持久化)
   - JSONL 格式存储

2. **记忆存储**
   - MemoryStore (MEMORY.md, HISTORY.md)
   - 记忆整合逻辑

3. **技能系统**
   - 技能加载器
   - 技能执行器

### 阶段6: 高级功能 (第13-14周)

1. **子代理管理**
   - SubagentManager
   - 并发子代理执行

2. **定时任务**
   - CronService
   - 任务调度和执行

3. **心跳服务**
   - 健康检查
   - 状态监控

### 阶段7: 测试和优化 (第15-16周)

1. **单元测试**
   - 工具测试
   - LLM Provider 测试
   - 会话管理测试

2. **集成测试**
   - 渠道端到端测试
   - 消息流测试

3. **性能优化**
   - 连接池配置
   - 内存优化
   - 并发调优

---

## 关键文件映射

| Python 原文件 | Java 对应文件 |
|--------------|--------------|
| `agent/loop.py` | `agent/AgentLoop.java` |
| `agent/tools/base.py` | `agent/tools/Tool.java` |
| `agent/tools/registry.py` | `agent/ToolRegistry.java` |
| `agent/tools/filesystem.py` | `agent/tools/FileTool.java` |
| `agent/tools/shell.py` | `agent/tools/ShellTool.java` |
| `agent/tools/web.py` | `agent/tools/WebTool.java` |
| `agent/context.py` | `agent/ContextBuilder.java` |
| `bus/events.py` | `bus/InboundMessage.java`, `bus/OutboundMessage.java` |
| `bus/queue.py` | `bus/MessageBus.java` |
| `channels/base.py` | `channels/Channel.java` |
| `channels/manager.py` | `channels/ChannelManager.java` |
| `channels/telegram.py` | `channels/telegram/TelegramChannel.java` |
| `providers/base.py` | `llm/LLMProvider.java` |
| `providers/litellm_provider.py` | `llm/LangChain4jProvider.java` |
| `session/manager.py` | `session/SessionManager.java` |
| `config/schema.py` | `config/NanobotProperties.java` |
| `cli/commands.py` | `api/GatewayController.java` |

---

## 验证计划

### 1. 功能验证

- [ ] LLM 调用正常 (支持多个提供商)
- [ ] 工具调用和执行正确
- [ ] 文件读写操作安全
- [ ] Shell 命令执行和超时
- [ ] Web 搜索和抓取
- [ ] 会话持久化
- [ ] 记忆整合

### 2. 渠道验证

- [ ] Telegram 消息收发
- [ ] Discord 连接和消息
- [ ] Slack Socket Mode 连接
- [ ] WhatsApp 消息处理
- [ ] 多渠道并发运行

### 3. 性能验证

- [ ] 消息响应时间 < 5秒
- [ ] 并发处理能力 > 100 QPS
- [ ] 内存使用稳定
- [ ] WebSocket 连接稳定性

### 4. 企业级特性

- [ ] 健康检查端点
- [ ] 指标监控 (Micrometer)
- [ ] 日志结构化
- [ ] 配置热更新
- [ ] 优雅关闭

---

## 注意事项

1. **异步编程**: Spring WebFlux 使用响应式编程，需要避免阻塞操作，外部调用使用 `.subscribeOn(Schedulers.boundedElastic())`

2. **异常处理**: 使用 Reactor 的 `.onErrorResume()` 处理异常，确保服务可用性

3. **资源管理**: 使用 `.doFinally()` 或 try-with-resources 确保资源释放

4. **线程安全**: 使用 `ConcurrentHashMap` 和不可变对象保证线程安全

5. **连接池**: 配置 HTTP 客户端连接池，避免频繁创建连接

6. **背压处理**: 消息总线使用 `onBackpressureBuffer()` 处理高并发场景

---

## 参考

- Spring Boot 文档: https://spring.io/projects/spring-boot
- Spring WebFlux: https://docs.spring.io/spring-framework/reference/web/webflux.html
- LangChain4j: https://docs.langchain4j.dev/
- Project Reactor: https://projectreactor.io/
