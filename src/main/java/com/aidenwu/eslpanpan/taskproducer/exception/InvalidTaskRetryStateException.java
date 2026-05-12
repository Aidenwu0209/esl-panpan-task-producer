package com.aidenwu.eslpanpan.taskproducer.exception;

import com.aidenwu.eslpanpan.taskproducer.domain.TaskStatus;
import java.util.UUID;

public class InvalidTaskRetryStateException extends RuntimeException {

    public InvalidTaskRetryStateException(UUID taskUuid, TaskStatus status) {
        super("Task " + taskUuid + " is " + status + " and cannot be retried");
    }
}
