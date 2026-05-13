# ESL PanPan Task Producer

`esl-panpan-task-producer` 是攀攀电子价签 MVP 的任务生产者服务。它负责接收后台业务动作，生成统一任务消息，持久化任务状态，并把任务投递到 RabbitMQ。它是后台业务系统和协议消费者之间的边界服务。

本仓库适合独立运行、独立测试，也可以与以下仓库组成完整链路：

- `eink-label-template-admin`：业务后台、商品/AP/价签/模板管理、真实下发入口。
- `eink-label-template-editor`：电子价签模板可视化编辑器。
- `esl-panpan-protocol-consumer`：RabbitMQ 消费、攀攀 MQTT 协议转换、AP/ESL ACK 与 report 处理。

## 职责边界

本服务负责：

- 提供业务任务创建 API。
- 生成标准化 JSON 任务消息。
- 写入 `command_task` 任务表。
- 投递任务到 RabbitMQ 的 `panpan.command.queue`。
- 消费 consumer 回传的状态事件，形成状态闭环。
- 提供任务查询、分页筛选、失败/超时重试。
- 定期把长期没有终态反馈的活跃任务标记为 `TIMEOUT`。

本服务不负责：

- MQTT 连接、topic 生成、攀攀 payload 生成。
- AP ACK、ESL report、reqkey、密钥回复处理。
- 模板编辑、商品管理、门店/AP/价签管理。
- 真实硬件/AP 的协议适配细节。

## 系统位置

```mermaid
flowchart LR
  Admin["eink-label-template-admin\n后台业务系统"] -->|HTTP API| Producer["task-producer\n统一任务生产"]
  Producer -->|RabbitMQ command| Consumer["protocol-consumer\n协议消费与 MQTT 下发"]
  Consumer -->|MQTT| AP["AP / 网关"]
  AP --> ESL["电子价签"]
  ESL -->|MQTT report| Consumer
  Consumer -->|RabbitMQ status event| Producer
  Admin -->|查询任务状态| Producer
```

## 技术栈

| 分类 | 技术 |
| --- | --- |
| Runtime | Java 17 |
| Framework | Spring Boot 3.4.x |
| Web/API | Spring MVC, Validation, Jackson |
| MQ | Spring AMQP, RabbitMQ |
| Database | MySQL 8, Spring Data JPA, Flyway |
| Tests | JUnit 5, Spring Boot Test, Testcontainers |
| Build | Maven Wrapper |

## 快速启动

### 四仓联合启动方式

四仓联调时，RabbitMQ 建议复用 `esl-panpan-protocol-consumer` 仓库的共享 RabbitMQ，默认 AMQP 端口为 `5673`。producer 自己只需要启动 MySQL。

```bash
cd /path/to/esl-panpan-task-producer
docker compose up -d mysql
SERVER_PORT=18080 ./mvnw spring-boot:run
```

启动后 API 地址：

```plain
http://127.0.0.1:18080
```

### 单仓独立启动方式

如果只运行 producer 本仓库，可以启动本仓库自己的 MySQL 和 RabbitMQ。此时本仓库 RabbitMQ 暴露在 `5672`，需要显式覆盖应用的 RabbitMQ 端口：

```bash
cd /path/to/esl-panpan-task-producer
docker compose up -d
SPRING_RABBITMQ_PORT=5672 ./mvnw spring-boot:run
```

默认 API 地址：

```plain
http://127.0.0.1:8080
```

## 本地依赖

本仓库的 `docker-compose.yml` 提供：

| 服务 | 宿主端口 | 账号 | 密码 | 用途 |
| --- | --- | --- | --- | --- |
| MySQL | `3306` | `panpan` | `panpan` | producer 任务库 `esl_panpan_task` |
| RabbitMQ | `5672` | `panpan` | `panpan` | 单仓运行时的命令队列 |
| RabbitMQ Management | `15672` | `panpan` | `panpan` | 单仓 RabbitMQ 管理台 |

四仓联调时常用共享依赖：

| 依赖 | 推荐来源 | 端口 |
| --- | --- | --- |
| producer MySQL | 本仓库 `docker compose up -d mysql` | `3306` |
| RabbitMQ | consumer 仓库 `docker compose up -d rabbitmq` | `5673` / `15673` |
| consumer MySQL | consumer 仓库 `docker compose up -d mysql` | `3307` |
| EMQX/MQTT | consumer 仓库 `docker compose up -d emqx` | `1883` / `18083` |

## 配置项

| 配置 | 默认值 | 说明 |
| --- | --- | --- |
| `SERVER_PORT` | `8080` | HTTP API 端口，四仓联调推荐 `18080` |
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://localhost:3306/esl_panpan_task...` | producer 数据库 |
| `SPRING_DATASOURCE_USERNAME` | `panpan` | 数据库用户名 |
| `SPRING_DATASOURCE_PASSWORD` | `panpan` | 数据库密码 |
| `SPRING_RABBITMQ_HOST` | `localhost` | RabbitMQ host |
| `SPRING_RABBITMQ_PORT` | `5673` | RabbitMQ AMQP 端口，默认对齐 consumer 共享 RabbitMQ |
| `SPRING_RABBITMQ_USERNAME` | `panpan` | RabbitMQ 用户名 |
| `SPRING_RABBITMQ_PASSWORD` | `panpan` | RabbitMQ 密码 |
| `app.task-reconciliation.enabled` | `true` | 是否启用 stale 任务对账 |
| `app.task-reconciliation.stale-after` | `PT30M` | 活跃任务多久未更新后标记为超时 |
| `app.task-reconciliation.scan-interval` | `60000` | 对账扫描间隔，毫秒 |
| `app.task-reconciliation.batch-size` | `200` | 单次扫描最大处理数 |

四仓联调示例：

```bash
SPRING_DATASOURCE_URL='jdbc:mysql://localhost:3306/esl_panpan_task?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai' \
SPRING_RABBITMQ_PORT=5673 \
SERVER_PORT=18080 \
./mvnw spring-boot:run
```

## RabbitMQ 契约

| 用途 | exchange | queue | routing key |
| --- | --- | --- | --- |
| 生产者发出命令 | `esl.command.exchange` | `panpan.command.queue` | `panpan.command` |
| consumer 回传状态 | `esl.task.status.exchange` | `panpan.producer.status.queue` | `panpan.task.status` |
| 死信 | `esl.dead.exchange` | `panpan.dead.queue` | fanout / bound routing |

producer 只发布 command，并消费 status event。MQTT 与设备协议由 consumer 负责。

## REST API

### 创建任务

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/panpan/ap/bind-shop` | AP 绑定门店 |
| `POST` | `/api/panpan/ap/time-sync` | AP 时间同步 |
| `POST` | `/api/panpan/templates/publish` | 模板发布 |
| `POST` | `/api/panpan/fonts/publish` | 字体发布 |
| `POST` | `/api/panpan/tags/update` | 电子价签商品更新 |

### 查询与重试

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/tasks/{taskUuid}` | 查询单个任务 |
| `GET` | `/api/tasks?status=QUEUED&messageType=TAG_UPDATE&page=0&size=20` | 分页筛选任务 |
| `POST` | `/api/tasks/{taskUuid}/retry` | 重试 `FAILED` 或 `TIMEOUT` 任务 |

## 示例：提交价签更新任务

```bash
TASK_UUID="$(uuidgen | tr '[:upper:]' '[:lower:]')"

curl -X POST http://127.0.0.1:18080/api/panpan/tags/update \
  -H 'Content-Type: application/json' \
  -d "{
    \"taskUuid\": \"${TASK_UUID}\",
    \"shopCode\": \"ZH01\",
    \"apCode\": \"ESLAP00000008\",
    \"tagId\": \"6597069770841\",
    \"templateName\": \"PRICEPROMO\",
    \"screenCode\": \"06\",
    \"modelDecimal\": 6,
    \"forceRefresh\": 1,
    \"product\": {
      \"productName\": \"脉动 维生素饮料青柠口味 600ML\",
      \"productCode\": \"6902538004045\",
      \"price\": \"10.80\",
      \"spec\": \"600ML\",
      \"qrContent\": \"esl.wdyc.cn\",
      \"promoPrice\": null
    },
    \"vendorTaskId\": 39138
  }"
```

查询状态：

```bash
curl "http://127.0.0.1:18080/api/tasks/${TASK_UUID}"
```

## 状态模型

| 状态 | 含义 |
| --- | --- |
| `CREATED` | 内部创建初始态 |
| `QUEUED` | 已写入任务表并投递 RabbitMQ |
| `PUBLISHED` | consumer 已转换并发布 MQTT |
| `AP_ACKED` | AP 返回 ACK |
| `ESL_REPORTED` | ESL report 表示价签有刷新/状态上报 |
| `SUCCESS` | 预留成功终态 |
| `FAILED` | 生产或投递失败 |
| `TIMEOUT` | 超时未收到终态 |

状态事件按进度单调推进。迟到的 `AP_ACK` 不会把已经进入 `ESL_REPORTED` 的任务回退。

## 数据表

| 表 | 说明 |
| --- | --- |
| `command_task` | producer 任务主表，保存 payload、状态、时间戳、最后一次状态事件 |
| `command_task_event` | consumer 回传状态事件表，用于幂等、审计和排障 |
| `flyway_schema_history` | Flyway migration 历史 |

## 测试

```bash
./mvnw clean test
```

测试使用 Testcontainers 启动 MySQL 和 RabbitMQ，覆盖：

- 任务创建与幂等。
- RabbitMQ 投递。
- Controller 查询与重试。
- consumer 状态回传。
- 迟到 ACK 防回退。
- stale 活跃任务超时对账。

## 常见问题

### producer 已经 `QUEUED`，consumer 没有消费

优先检查 RabbitMQ 是否为同一套实例。四仓联调时 producer 应连接 `5673`，consumer 也连接 `5673`：

```bash
docker exec panpan-rabbitmq rabbitmqctl list_queues name messages consumers
```

如果 producer 单仓运行，请显式设置：

```bash
SPRING_RABBITMQ_PORT=5672 ./mvnw spring-boot:run
```

### producer 长时间停在 `QUEUED` 或 `PUBLISHED`

检查：

- consumer 是否运行。
- `panpan.command.queue` 是否有 consumer。
- `panpan.producer.status.queue` 是否有 producer 消费者。
- MQTT/AP/ESL 是否有 ACK/report 回来。

如果超过 `app.task-reconciliation.stale-after`，producer 会自动标记为 `TIMEOUT`，之后可以调用 retry。

### 本地端口冲突

四仓联调推荐：

- producer API：`18080`
- producer MySQL：`3306`
- consumer MySQL：`3307`
- RabbitMQ：`5673` / `15673`
- MQTT：`1883`
- admin：`10880`
- editor：`5173`

## 开发约定

- producer 只维护统一任务和状态闭环，不加入攀攀 MQTT payload 生成逻辑。
- 新任务类型需要同时更新 DTO、`TaskMessageType`、测试和 consumer 协议转换。
- RabbitMQ contract 变更必须同步更新 consumer README 和总产品文档。
- 修改状态推进逻辑时必须补充回归测试，尤其是迟到事件、重复事件和终态保护。
