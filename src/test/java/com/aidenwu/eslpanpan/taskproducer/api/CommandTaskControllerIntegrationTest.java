package com.aidenwu.eslpanpan.taskproducer.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aidenwu.eslpanpan.taskproducer.AbstractContainerTest;
import com.aidenwu.eslpanpan.taskproducer.config.RabbitMqProperties;
import com.aidenwu.eslpanpan.taskproducer.domain.CommandTask;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskMessageType;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskStatus;
import com.aidenwu.eslpanpan.taskproducer.repository.CommandTaskRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CommandTaskControllerIntegrationTest extends AbstractContainerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CommandTaskRepository commandTaskRepository;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private RabbitAdmin rabbitAdmin;

    @Autowired
    private RabbitMqProperties rabbitMqProperties;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void clean() {
        commandTaskRepository.deleteAll();
        rabbitAdmin.purgeQueue(rabbitMqProperties.commandQueue(), true);
        rabbitAdmin.purgeQueue(rabbitMqProperties.taskStatusQueue(), true);
        rabbitAdmin.purgeQueue(rabbitMqProperties.deadQueue(), true);
    }

    @Test
    void tagUpdateCreatesQueuedTaskPublishesOneRabbitMessageAndKeepsTaskUuidIdempotent() throws Exception {
        UUID taskUuid = UUID.randomUUID();

        mockMvc.perform(post("/api/panpan/tags/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tagUpdatePayload(taskUuid, "10.80")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.taskUuid").value(taskUuid.toString()))
                .andExpect(jsonPath("$.messageType").value("TAG_UPDATE"))
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.payload.brand").value("PANPAN"))
                .andExpect(jsonPath("$.payload.messageType").value("TAG_UPDATE"));

        mockMvc.perform(post("/api/panpan/tags/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tagUpdatePayload(taskUuid, "11.20")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.taskUuid").value(taskUuid.toString()))
                .andExpect(jsonPath("$.status").value("QUEUED"));

        assertThat(commandTaskRepository.count()).isEqualTo(1);
        CommandTask stored = commandTaskRepository.findByTaskUuid(taskUuid).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(TaskStatus.QUEUED);
        assertThat(objectMapper.readTree(stored.getPayloadJson()).get("product").get("price").asText())
                .isEqualTo("10.80");

        JsonNode message = receiveCommandMessage();
        assertThat(message.get("taskUuid").asText()).isEqualTo(taskUuid.toString());
        assertThat(message.get("messageType").asText()).isEqualTo("TAG_UPDATE");
        assertThat(message.get("product").get("price").asText()).isEqualTo("10.80");
        assertThat(rabbitTemplate.receiveAndConvert(rabbitMqProperties.commandQueue(), 200)).isNull();

        mockMvc.perform(get("/api/tasks/{taskUuid}", taskUuid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskUuid").value(taskUuid.toString()))
                .andExpect(jsonPath("$.status").value("QUEUED"));

        mockMvc.perform(get("/api/tasks")
                        .param("status", "QUEUED")
                        .param("messageType", "TAG_UPDATE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].taskUuid").value(taskUuid.toString()));
    }

    @Test
    void retryFailedTaskReusesSameRecordAndRepublishesPayload() throws Exception {
        UUID taskUuid = UUID.randomUUID();
        CommandTask failedTask = new CommandTask(
                taskUuid,
                TaskMessageType.TAG_UPDATE,
                "PANPAN",
                objectMapper.writeValueAsString(objectMapper.readTree(tagUpdatePayload(taskUuid, "10.80")))
        );
        failedTask.markFailed("initial broker failure");
        commandTaskRepository.saveAndFlush(failedTask);

        mockMvc.perform(post("/api/tasks/{taskUuid}/retry", taskUuid))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.taskUuid").value(taskUuid.toString()))
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.retryCount").value(1))
                .andExpect(jsonPath("$.errorMessage").doesNotExist());

        assertThat(commandTaskRepository.count()).isEqualTo(1);
        CommandTask stored = commandTaskRepository.findByTaskUuid(taskUuid).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(TaskStatus.QUEUED);
        assertThat(stored.getRetryCount()).isEqualTo(1);

        JsonNode message = receiveCommandMessage();
        assertThat(message.get("taskUuid").asText()).isEqualTo(taskUuid.toString());
    }

    @Test
    void retryQueuedTaskReturnsConflictAndDoesNotRepublish() throws Exception {
        UUID taskUuid = UUID.randomUUID();
        CommandTask queuedTask = new CommandTask(
                taskUuid,
                TaskMessageType.AP_TIME_SYNC,
                "PANPAN",
                "{\"taskUuid\":\"" + taskUuid + "\",\"apCode\":\"ESLAP00000008\",\"messageType\":\"AP_TIME_SYNC\",\"brand\":\"PANPAN\"}"
        );
        queuedTask.markQueued();
        commandTaskRepository.saveAndFlush(queuedTask);

        mockMvc.perform(post("/api/tasks/{taskUuid}/retry", taskUuid))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Task cannot be retried"));

        assertThat(rabbitTemplate.receiveAndConvert(rabbitMqProperties.commandQueue(), 200)).isNull();
    }

    @Test
    void invalidRequestReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/panpan/ap/bind-shop")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"taskUuid\":\"" + UUID.randomUUID() + "\",\"apCode\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"));
    }

    private JsonNode receiveCommandMessage() {
        Object received = rabbitTemplate.receiveAndConvert(rabbitMqProperties.commandQueue(), 5000);
        assertThat(received).isNotNull();
        return objectMapper.valueToTree(received);
    }

    private String tagUpdatePayload(UUID taskUuid, String price) {
        return """
                {
                  "taskUuid": "%s",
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
                    "price": "%s",
                    "brand": "",
                    "spec": "600ML",
                    "qrContent": "esl.wdyc.cn",
                    "promoPrice": null
                  },
                  "vendorTaskId": 39138
                }
                """.formatted(taskUuid, price);
    }
}
