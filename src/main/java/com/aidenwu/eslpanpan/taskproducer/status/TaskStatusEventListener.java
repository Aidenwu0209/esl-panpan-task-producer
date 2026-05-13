package com.aidenwu.eslpanpan.taskproducer.status;

import com.aidenwu.eslpanpan.taskproducer.domain.TaskMessageType;
import com.aidenwu.eslpanpan.taskproducer.service.CommandTaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class TaskStatusEventListener {

    private final CommandTaskService commandTaskService;

    @RabbitListener(queues = "${app.rabbit.task-status-queue}")
    public void consume(TaskStatusEvent event) {
        commandTaskService.applyStatusEvent(event)
                .ifPresentOrElse(
                        task -> log.debug("Applied status event taskUuid={} status={}", task.getTaskUuid(), task.getStatus()),
                        () -> logIgnoredUnknownTask(event)
                );
    }

    private void logIgnoredUnknownTask(TaskStatusEvent event) {
        if (event.messageType() == TaskMessageType.TAG_KEY_REPLY) {
            log.debug("Ignored internal consumer status event for unknown taskUuid={}", event.taskUuid());
            return;
        }
        log.warn("Ignored status event for unknown taskUuid={}", event.taskUuid());
    }
}
