package com.aidenwu.eslpanpan.taskproducer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aidenwu.eslpanpan.taskproducer.api.dto.ApTimeSyncRequest;
import com.aidenwu.eslpanpan.taskproducer.domain.CommandTask;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskMessageType;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskStatus;
import com.aidenwu.eslpanpan.taskproducer.exception.InvalidTaskRetryStateException;
import com.aidenwu.eslpanpan.taskproducer.publisher.CommandTaskPublisher;
import com.aidenwu.eslpanpan.taskproducer.repository.CommandTaskEventRepository;
import com.aidenwu.eslpanpan.taskproducer.repository.CommandTaskRepository;
import com.aidenwu.eslpanpan.taskproducer.status.TaskStatusEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class CommandTaskServiceTest {

    @Mock
    private CommandTaskRepository commandTaskRepository;

    @Mock
    private CommandTaskPublisher commandTaskPublisher;

    @Mock
    private CommandTaskEventRepository commandTaskEventRepository;

    private CommandTaskService commandTaskService;

    @BeforeEach
    void setUp() {
        commandTaskService = new CommandTaskService(
                commandTaskRepository,
                commandTaskPublisher,
                commandTaskEventRepository,
                new ObjectMapper()
        );
    }

    @Test
    void createTaskMarksFailedWhenRabbitPublishFails() {
        UUID taskUuid = UUID.randomUUID();
        ApTimeSyncRequest request = new ApTimeSyncRequest(taskUuid, "ESLAP00000008");
        when(commandTaskRepository.findByTaskUuid(taskUuid)).thenReturn(Optional.empty());
        when(commandTaskRepository.saveAndFlush(any(CommandTask.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doThrow(new AmqpException("broker is unavailable")).when(commandTaskPublisher).publish(any());

        CommandTask task = commandTaskService.createTask(TaskMessageType.AP_TIME_SYNC, taskUuid, request);

        assertThat(task.getStatus()).isEqualTo(TaskStatus.FAILED);
        assertThat(task.getErrorMessage()).isEqualTo("broker is unavailable");
        assertThat(task.getPayloadJson()).contains("\"messageType\":\"AP_TIME_SYNC\"");
        assertThat(task.getPayloadJson()).contains("\"brand\":\"PANPAN\"");
    }

    @Test
    void createTaskReturnsExistingTaskWithoutPublishingAgain() {
        UUID taskUuid = UUID.randomUUID();
        CommandTask existing = new CommandTask(
                taskUuid,
                TaskMessageType.AP_TIME_SYNC,
                "PANPAN",
                "{\"taskUuid\":\"" + taskUuid + "\",\"messageType\":\"AP_TIME_SYNC\",\"brand\":\"PANPAN\"}"
        );
        existing.markQueued();
        when(commandTaskRepository.findByTaskUuid(taskUuid)).thenReturn(Optional.of(existing));

        CommandTask task = commandTaskService.createTask(
                TaskMessageType.AP_TIME_SYNC,
                taskUuid,
                new ApTimeSyncRequest(taskUuid, "ESLAP00000008")
        );

        assertThat(task).isSameAs(existing);
        verify(commandTaskRepository, never()).saveAndFlush(any());
        verify(commandTaskPublisher, never()).publish(any());
    }

    @Test
    void retryRepublishesFailedTaskAndMarksQueued() {
        UUID taskUuid = UUID.randomUUID();
        CommandTask failedTask = new CommandTask(
                taskUuid,
                TaskMessageType.AP_TIME_SYNC,
                "PANPAN",
                "{\"taskUuid\":\"" + taskUuid + "\",\"apCode\":\"ESLAP00000008\",\"messageType\":\"AP_TIME_SYNC\",\"brand\":\"PANPAN\"}"
        );
        failedTask.markFailed("previous failure");
        when(commandTaskRepository.findByTaskUuid(taskUuid)).thenReturn(Optional.of(failedTask));

        CommandTask retried = commandTaskService.retry(taskUuid);

        assertThat(retried.getStatus()).isEqualTo(TaskStatus.QUEUED);
        assertThat(retried.getRetryCount()).isEqualTo(1);
        assertThat(retried.getErrorMessage()).isNull();
        verify(commandTaskPublisher).publish(any());
    }

    @Test
    void retryRejectsNonFailedTask() {
        UUID taskUuid = UUID.randomUUID();
        CommandTask queuedTask = new CommandTask(
                taskUuid,
                TaskMessageType.AP_TIME_SYNC,
                "PANPAN",
                "{\"taskUuid\":\"" + taskUuid + "\",\"messageType\":\"AP_TIME_SYNC\",\"brand\":\"PANPAN\"}"
        );
        queuedTask.markQueued();
        when(commandTaskRepository.findByTaskUuid(taskUuid)).thenReturn(Optional.of(queuedTask));

        assertThatThrownBy(() -> commandTaskService.retry(taskUuid))
                .isInstanceOf(InvalidTaskRetryStateException.class);
        verify(commandTaskPublisher, never()).publish(any());
    }

    @Test
    void applyStatusEventAdvancesTaskAndIgnoresOlderStatus() {
        UUID taskUuid = UUID.randomUUID();
        CommandTask task = new CommandTask(
                taskUuid,
                TaskMessageType.TAG_UPDATE,
                "PANPAN",
                "{\"taskUuid\":\"" + taskUuid + "\",\"messageType\":\"TAG_UPDATE\",\"brand\":\"PANPAN\"}"
        );
        task.markQueued();
        when(commandTaskRepository.findByTaskUuid(taskUuid)).thenReturn(Optional.of(task));

        commandTaskService.applyStatusEvent(new TaskStatusEvent(
                UUID.randomUUID(),
                taskUuid,
                TaskMessageType.TAG_UPDATE,
                TaskStatus.PUBLISHED,
                "MQTT_PUBLISHED",
                "protocol-consumer",
                Instant.parse("2026-05-13T06:00:00Z"),
                "ESLAP00000008",
                "6597069770841",
                39138L,
                "esl/server/data/ZH01",
                "MQTT publish succeeded",
                null
        ));

        assertThat(task.getStatus()).isEqualTo(TaskStatus.PUBLISHED);
        assertThat(task.getPublishedAt()).isEqualTo(Instant.parse("2026-05-13T06:00:00Z"));
        assertThat(task.getLastStatusStage()).isEqualTo("MQTT_PUBLISHED");

        commandTaskService.applyStatusEvent(new TaskStatusEvent(
                UUID.randomUUID(),
                taskUuid,
                TaskMessageType.TAG_UPDATE,
                TaskStatus.QUEUED,
                "CONSUMED",
                "protocol-consumer",
                Instant.parse("2026-05-13T05:59:59Z"),
                "ESLAP00000008",
                "6597069770841",
                39138L,
                null,
                "Late consumed event",
                null
        ));

        assertThat(task.getStatus()).isEqualTo(TaskStatus.PUBLISHED);
        assertThat(task.getLastStatusStage()).isEqualTo("MQTT_PUBLISHED");
    }

    @Test
    void applyStatusEventDoesNotRegressVisibleStageWhenLateAckArrivesAfterReport() {
        UUID taskUuid = UUID.randomUUID();
        CommandTask task = new CommandTask(
                taskUuid,
                TaskMessageType.TAG_UPDATE,
                "PANPAN",
                "{\"taskUuid\":\"" + taskUuid + "\",\"messageType\":\"TAG_UPDATE\",\"brand\":\"PANPAN\"}"
        );
        task.markQueued();
        when(commandTaskRepository.findByTaskUuid(taskUuid)).thenReturn(Optional.of(task));

        commandTaskService.applyStatusEvent(new TaskStatusEvent(
                UUID.randomUUID(),
                taskUuid,
                TaskMessageType.TAG_UPDATE,
                TaskStatus.ESL_REPORTED,
                "ESL_REPORTED",
                "protocol-consumer",
                Instant.parse("2026-05-13T06:00:10Z"),
                "ESLAP00000008",
                "6597069770841",
                39138L,
                "esl/ap/report/tag/ESLAP00000008",
                null,
                null
        ));

        commandTaskService.applyStatusEvent(new TaskStatusEvent(
                UUID.randomUUID(),
                taskUuid,
                TaskMessageType.TAG_UPDATE,
                TaskStatus.ESL_REPORTED,
                "AP_ACK",
                "protocol-consumer",
                Instant.parse("2026-05-13T06:00:11Z"),
                "ESLAP00000008",
                "6597069770841",
                39138L,
                "esl/ap/ack/ESLAP00000008",
                "Late AP ACK received",
                null
        ));

        assertThat(task.getStatus()).isEqualTo(TaskStatus.ESL_REPORTED);
        assertThat(task.getLastStatusStage()).isEqualTo("ESL_REPORTED");
        assertThat(task.getLastStatusTopic()).isEqualTo("esl/ap/report/tag/ESLAP00000008");
    }

    @Test
    void markStaleTasksTimedOutUsesProducerReconciliationStage() {
        UUID taskUuid = UUID.randomUUID();
        Instant cutoff = Instant.parse("2026-05-13T06:30:00Z");
        CommandTask task = new CommandTask(
                taskUuid,
                TaskMessageType.TAG_UPDATE,
                "PANPAN",
                "{\"taskUuid\":\"" + taskUuid + "\",\"messageType\":\"TAG_UPDATE\",\"brand\":\"PANPAN\"}"
        );
        task.markQueued();
        when(commandTaskRepository.findByStatusInAndUpdatedAtBeforeOrderByUpdatedAtAsc(any(), eq(cutoff), any(Pageable.class)))
                .thenReturn(List.of(task));

        int reconciled = commandTaskService.markStaleTasksTimedOut(cutoff, 200);

        assertThat(reconciled).isEqualTo(1);
        assertThat(task.getStatus()).isEqualTo(TaskStatus.TIMEOUT);
        assertThat(task.getLastStatusStage()).isEqualTo("PRODUCER_STALE_TIMEOUT");
        assertThat(task.getErrorMessage()).contains("No terminal consumer status");
        verify(commandTaskEventRepository).save(any());
    }
}
