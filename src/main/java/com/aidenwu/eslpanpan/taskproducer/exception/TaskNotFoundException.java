package com.aidenwu.eslpanpan.taskproducer.exception;

import java.util.UUID;

public class TaskNotFoundException extends RuntimeException {

    public TaskNotFoundException(UUID taskUuid) {
        super("Task not found: " + taskUuid);
    }
}
