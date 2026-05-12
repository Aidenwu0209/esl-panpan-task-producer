package com.aidenwu.eslpanpan.taskproducer.domain;

public enum TaskStatus {
    CREATED,
    QUEUED,
    PUBLISHED,
    AP_ACKED,
    ESL_REPORTED,
    SUCCESS,
    FAILED,
    TIMEOUT
}
