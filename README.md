# 攀攀电子价签 MVP 任务生产者

这个服务只实现《第一版 MVP 的生产者与消费者设计.md》中的生产者职责：

1. 接收业务动作。
2. 生成统一任务消息。
3. 写入 `command_task`。
4. 投递 RabbitMQ。
5. 提供任务查询和失败重试。

明确不做 MQTT、EMQX、攀攀 Topic、攀攀 payload、AP ACK、ESL report/tag、`PanPanAdapter`、`PanPanWtagBuilder`。

## 技术栈

- Java 17
- Spring Boot 3.x
- Maven
- Spring Web
- Spring AMQP
- Spring Data JPA
- MySQL 8
- Flyway
- Lombok
- Jackson
- Validation
- JUnit 5
- Testcontainers
- Docker Compose

## RabbitMQ 契约

| 名称 | 值 |
| --- | --- |
| command exchange | `esl.command.exchange` |
| command queue | `panpan.command.queue` |
| routing key | `panpan.command` |
| dead exchange | `esl.dead.exchange` (`fanout`) |
| dead queue | `panpan.dead.queue` |

`panpan.command.queue` 配置了死信交换机 `esl.dead.exchange`。

## 本地启动

四仓联调优先复用 `esl-panpan-protocol-consumer` 的共享 RabbitMQ：

```bash
docker compose up -d mysql
SERVER_PORT=18080 ./mvnw spring-boot:run
```

只单独运行 producer 仓库时，可以启动本仓库 RabbitMQ，并把应用指回 `5672`：

```bash
docker compose up -d
SPRING_RABBITMQ_PORT=5672 ./mvnw spring-boot:run
```

如果本机没有 Maven，`./mvnw` 会下载项目本地 Maven 运行时。

如果 `8080` 已被占用，可以临时指定端口：

```bash
SERVER_PORT=18080 ./mvnw spring-boot:run
```

服务默认地址：

- API: `http://localhost:8080`
- RabbitMQ Management: `http://localhost:15673`，账号 `panpan`，密码 `panpan`
- MySQL: `localhost:3306/esl_panpan_task`，账号 `panpan`，密码 `panpan`

四仓本地联调时 producer 和 protocol-consumer 必须连同一个 RabbitMQ。默认 AMQP 端口为 `5673`，与
`esl-panpan-protocol-consumer` 的共享 RabbitMQ 对齐；如果只启动本仓库 `docker compose` 里的 RabbitMQ，
请显式指定：

```bash
SPRING_RABBITMQ_PORT=5672 ./mvnw spring-boot:run
```

常用覆盖项：

```bash
SPRING_DATASOURCE_URL='jdbc:mysql://localhost:3306/esl_panpan_task?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai' \
SPRING_RABBITMQ_PORT=5673 \
SERVER_PORT=18080 \
./mvnw spring-boot:run
```

## 测试

```bash
./mvnw clean test
```

测试使用 Testcontainers 启动 MySQL 和 RabbitMQ，覆盖任务创建、幂等、RabbitMQ 投递、失败重试、Controller 和 Repository。

## REST API

### AP 绑定门店

```bash
curl -X POST http://localhost:8080/api/panpan/ap/bind-shop \
  -H 'Content-Type: application/json' \
  -d '{
    "taskUuid": "903d5240-5770-49f3-acdd-43fa4f0034e5",
    "apCode": "ESLAP00000008",
    "shopCode": "ZH01",
    "shopId": 1,
    "shopNo": 1
  }'
```

### AP 时间同步

```bash
curl -X POST http://localhost:8080/api/panpan/ap/time-sync \
  -H 'Content-Type: application/json' \
  -d '{
    "taskUuid": "11111111-1111-1111-1111-111111111111",
    "apCode": "ESLAP00000008"
  }'
```

### 模板发布

```bash
curl -X POST http://localhost:8080/api/panpan/templates/publish \
  -H 'Content-Type: application/json' \
  -d '{
    "taskUuid": "22222222-2222-2222-2222-222222222222",
    "shopCode": "ZH01",
    "templateName": "促销价签",
    "screenCode": "05",
    "fileName": "促销价签_05.json",
    "fileMd5": "a9734007c15984557e4e0aa3db4d73c5",
    "downloadUrl": "http://your-domain/api/res/templ/loadtemple",
    "tenantId": "tenant-id"
  }'
```

### 字体发布

```bash
curl -X POST http://localhost:8080/api/panpan/fonts/publish \
  -H 'Content-Type: application/json' \
  -d '{
    "taskUuid": "33333333-3333-3333-3333-333333333333",
    "shopCode": "ZH01",
    "fontName": "AlibabaPuHuiTi-3-55-RegularL3.ttf",
    "fontMd5": "479b3d25843937722d28962d87cbc5b4",
    "downloadUrl": "http://your-domain/api/res/templ/loadfont"
  }'
```

### 价签更新

```bash
curl -X POST http://localhost:8080/api/panpan/tags/update \
  -H 'Content-Type: application/json' \
  -d '{
    "taskUuid": "3db4b81b-da87-4aa1-b8bb-ab2adf785558",
    "shopCode": "ZH01",
    "apCode": "ESLAP00000008",
    "tagId": "6597069770841",
    "templateName": "PRICEPROMO",
    "screenCode": "06",
    "modelDecimal": 6,
    "forceRefresh": 1,
    "product": {
      "productName": "脉动 维生素饮料青柠口味 600ML",
      "productCode": "6902538004045",
      "price": "10.80",
      "brand": "",
      "spec": "600ML",
      "qrContent": "esl.wdyc.cn",
      "promoPrice": null
    },
    "vendorTaskId": 39138
  }'
```

### 查询任务

```bash
curl http://localhost:8080/api/tasks/3db4b81b-da87-4aa1-b8bb-ab2adf785558
curl 'http://localhost:8080/api/tasks?status=QUEUED&messageType=TAG_UPDATE&page=0&size=20'
```

### 失败重试

只有 `FAILED` 或 `TIMEOUT` 状态任务可以重试。重试不会新建任务记录，只会重新投递原始统一任务消息。

```bash
curl -X POST http://localhost:8080/api/tasks/3db4b81b-da87-4aa1-b8bb-ab2adf785558/retry
```

## 幂等规则

`taskUuid` 是唯一业务幂等键。

- 首次提交：写入 `command_task`，投递 RabbitMQ。
- 重复提交同一个 `taskUuid`：直接返回已有任务，不重复入库，不重复投递。
- 投递成功：状态为 `QUEUED`。
- 投递失败：状态为 `FAILED`，记录 `errorMessage`。
- 失败重试：复用原任务 payload，成功后状态回到 `QUEUED`。
