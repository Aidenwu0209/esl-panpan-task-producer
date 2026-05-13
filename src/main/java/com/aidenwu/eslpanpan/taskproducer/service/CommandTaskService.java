package com.aidenwu.eslpanpan.taskproducer.service;

import com.aidenwu.eslpanpan.taskproducer.domain.CommandTask;
import com.aidenwu.eslpanpan.taskproducer.domain.CommandTaskEvent;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskMessageType;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskStatus;
import com.aidenwu.eslpanpan.taskproducer.exception.InvalidTaskRetryStateException;
import com.aidenwu.eslpanpan.taskproducer.exception.TaskNotFoundException;
import com.aidenwu.eslpanpan.taskproducer.publisher.CommandTaskPublisher;
import com.aidenwu.eslpanpan.taskproducer.repository.CommandTaskEventRepository;
import com.aidenwu.eslpanpan.taskproducer.repository.CommandTaskRepository;
import com.aidenwu.eslpanpan.taskproducer.status.TaskStatusEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CommandTaskService {

    private static final String BRAND = "PANPAN";
    private static final List<TaskStatus> RECONCILABLE_STATUSES = List.of(
            TaskStatus.QUEUED,
            TaskStatus.PUBLISHED,
            TaskStatus.AP_ACKED
    );

    private final CommandTaskRepository commandTaskRepository;
    private final CommandTaskPublisher commandTaskPublisher;
    private final CommandTaskEventRepository commandTaskEventRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public CommandTask createTask(TaskMessageType messageType, UUID taskUuid, Object request) {
        return commandTaskRepository.findByTaskUuid(taskUuid)
                .orElseGet(() -> createAndDispatch(messageType, taskUuid, request));
    }

    @Transactional(readOnly = true)
    public CommandTask getTask(UUID taskUuid) {
        return commandTaskRepository.findByTaskUuid(taskUuid)
                .orElseThrow(() -> new TaskNotFoundException(taskUuid));
    }

    @Transactional(readOnly = true)
    public Page<CommandTask> listTasks(TaskStatus status, TaskMessageType messageType, Pageable pageable) {
        if (status != null && messageType != null) {
            return commandTaskRepository.findAllByStatusAndMessageType(status, messageType, pageable);
        }
        if (status != null) {
            return commandTaskRepository.findAllByStatus(status, pageable);
        }
        if (messageType != null) {
            return commandTaskRepository.findAllByMessageType(messageType, pageable);
        }
        return commandTaskRepository.findAll(pageable);
    }

    @Transactional
    public CommandTask retry(UUID taskUuid) {
        CommandTask task = getTask(taskUuid);
        if (task.getStatus() != TaskStatus.FAILED && task.getStatus() != TaskStatus.TIMEOUT) {
            throw new InvalidTaskRetryStateException(taskUuid, task.getStatus());
        }
        task.markRetryAttempt();
        dispatch(task);
        return task;
    }

    @Transactional
    public Optional<CommandTask> applyStatusEvent(TaskStatusEvent event) {
        if (event.eventId() != null && commandTaskEventRepository.existsByEventId(event.eventId())) {
            return commandTaskRepository.findByTaskUuid(event.taskUuid());
        }
        return commandTaskRepository.findByTaskUuid(event.taskUuid())
                .map(task -> {
                    TaskStatus from = task.getStatus();
                    boolean applied = task.applyExternalStatus(
                            event.status(),
                            event.occurredAt(),
                            event.stage(),
                            event.topic(),
                            event.message(),
                            event.errorMessage()
                    );
                    commandTaskEventRepository.save(CommandTaskEvent.from(event, from, task.getStatus(), applied));
                    return task;
                });
    }

    @Transactional
    public int markStaleTasksTimedOut(Instant cutoff, int batchSize) {
        List<CommandTask> staleTasks = commandTaskRepository.findByStatusInAndUpdatedAtBeforeOrderByUpdatedAtAsc(
                RECONCILABLE_STATUSES,
                cutoff,
                PageRequest.of(0, Math.max(1, batchSize))
        );
        Instant now = Instant.now();
        staleTasks.forEach(task -> {
            TaskStatus from = task.getStatus();
            TaskStatusEvent event = new TaskStatusEvent(
                    UUID.randomUUID(),
                    task.getTaskUuid(),
                    task.getMessageType(),
                    TaskStatus.TIMEOUT,
                    "PRODUCER_STALE_TIMEOUT",
                    "task-producer-reconciler",
                    now,
                    null,
                    null,
                    null,
                    null,
                    "Producer marked stale active task as timed out",
                    "No terminal consumer status was observed before the producer reconciliation window"
            );
            boolean applied = task.applyExternalStatus(
                    event.status(),
                    event.occurredAt(),
                    event.stage(),
                    event.topic(),
                    event.message(),
                    event.errorMessage()
            );
            commandTaskEventRepository.save(CommandTaskEvent.from(event, from, task.getStatus(), applied));
        });
        return staleTasks.size();
    }

    private CommandTask createAndDispatch(TaskMessageType messageType, UUID taskUuid, Object request) {
        ObjectNode payload = objectMapper.valueToTree(request);
        payload.put("messageType", messageType.name());
        payload.put("brand", BRAND);

        CommandTask task = new CommandTask(taskUuid, messageType, BRAND, toJson(payload));
        try {
            commandTaskRepository.saveAndFlush(task);
        } catch (DataIntegrityViolationException ex) {
            return commandTaskRepository.findByTaskUuid(taskUuid)
                    .orElseThrow(() -> ex);
        }

        dispatch(task);
        return task;
    }

    private void dispatch(CommandTask task) {
        try {
            JsonNode payload = objectMapper.readTree(task.getPayloadJson());
            commandTaskPublisher.publish(payload);
            task.markQueued();
        } catch (Exception ex) {
            task.markFailed(rootMessage(ex));
        }
    }

    private String toJson(JsonNode payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to serialize task payload", ex);
        }
    }

    private String rootMessage(Exception ex) {
        Throwable cursor = ex;
        while (cursor.getCause() != null) {
            cursor = cursor.getCause();
        }
        return cursor.getMessage() == null ? ex.getClass().getSimpleName() : cursor.getMessage();
    }
}
