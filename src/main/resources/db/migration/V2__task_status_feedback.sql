ALTER TABLE command_task
    ADD COLUMN published_at TIMESTAMP(6) NULL AFTER queued_at,
    ADD COLUMN ap_acked_at TIMESTAMP(6) NULL AFTER published_at,
    ADD COLUMN esl_reported_at TIMESTAMP(6) NULL AFTER ap_acked_at,
    ADD COLUMN failed_at TIMESTAMP(6) NULL AFTER esl_reported_at,
    ADD COLUMN timeout_at TIMESTAMP(6) NULL AFTER failed_at,
    ADD COLUMN last_status_event_at TIMESTAMP(6) NULL AFTER last_retried_at,
    ADD COLUMN last_status_stage VARCHAR(64) NULL AFTER last_status_event_at,
    ADD COLUMN last_status_topic VARCHAR(255) NULL AFTER last_status_stage,
    ADD COLUMN last_status_message TEXT NULL AFTER last_status_topic,
    ADD INDEX idx_command_task_last_status_event_at (last_status_event_at);

CREATE TABLE command_task_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_id CHAR(36) NOT NULL,
    task_uuid CHAR(36) NOT NULL,
    message_type VARCHAR(64) NULL,
    stage VARCHAR(64) NULL,
    source VARCHAR(64) NULL,
    status_from VARCHAR(32) NULL,
    status_to VARCHAR(32) NULL,
    applied BIT NOT NULL,
    topic VARCHAR(255) NULL,
    message TEXT NULL,
    error_message TEXT NULL,
    occurred_at TIMESTAMP(6) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_command_task_event_event_id UNIQUE (event_id),
    INDEX idx_command_task_event_task_uuid (task_uuid),
    INDEX idx_command_task_event_occurred_at (occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
