package com.aidenwu.eslpanpan.taskproducer.status;

import com.aidenwu.eslpanpan.taskproducer.domain.TaskMessageType;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskStatus;
import java.time.Instant;
import java.util.UUID;

public record TaskStatusEvent(
        UUID eventId,
        UUID taskUuid,
        TaskMessageType messageType,
        TaskStatus status,
        String stage,
        String source,
        Instant occurredAt,
        String apCode,
        String tagId,
        Long vendorTaskId,
        String topic,
        String message,
        String errorMessage
) {
}
