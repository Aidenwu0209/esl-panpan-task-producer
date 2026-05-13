package com.aidenwu.eslpanpan.taskproducer.api.dto;

import com.aidenwu.eslpanpan.taskproducer.domain.CommandTask;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskMessageType;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.UUID;

public record TaskResponse(
        UUID taskUuid,
        TaskMessageType messageType,
        String brand,
        TaskStatus status,
        JsonNode payload,
        String errorMessage,
        int retryCount,
        Instant createdAt,
        Instant updatedAt,
        Instant queuedAt,
        Instant publishedAt,
        Instant apAckedAt,
        Instant eslReportedAt,
        Instant failedAt,
        Instant timeoutAt,
        Instant lastRetriedAt,
        Instant lastStatusEventAt,
        String lastStatusStage,
        String lastStatusTopic,
        String lastStatusMessage
) {

    public static TaskResponse from(CommandTask task, ObjectMapper objectMapper) {
        return new TaskResponse(
                task.getTaskUuid(),
                task.getMessageType(),
                task.getBrand(),
                task.getStatus(),
                readPayload(task, objectMapper),
                task.getErrorMessage(),
                task.getRetryCount(),
                task.getCreatedAt(),
                task.getUpdatedAt(),
                task.getQueuedAt(),
                task.getPublishedAt(),
                task.getApAckedAt(),
                task.getEslReportedAt(),
                task.getFailedAt(),
                task.getTimeoutAt(),
                task.getLastRetriedAt(),
                task.getLastStatusEventAt(),
                task.getLastStatusStage(),
                task.getLastStatusTopic(),
                task.getLastStatusMessage()
        );
    }

    private static JsonNode readPayload(CommandTask task, ObjectMapper objectMapper) {
        try {
            return objectMapper.readTree(task.getPayloadJson());
        } catch (Exception ex) {
            throw new IllegalStateException("Invalid task payload JSON for " + task.getTaskUuid(), ex);
        }
    }
}
