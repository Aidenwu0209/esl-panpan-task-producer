package com.aidenwu.eslpanpan.taskproducer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "command_task",
        uniqueConstraints = @UniqueConstraint(name = "uk_command_task_task_uuid", columnNames = "task_uuid")
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommandTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "task_uuid", nullable = false, length = 36, updatable = false)
    @JdbcTypeCode(SqlTypes.CHAR)
    private UUID taskUuid;

    @Enumerated(EnumType.STRING)
    @Column(name = "message_type", nullable = false, length = 64)
    private TaskMessageType messageType;

    @Column(name = "brand", nullable = false, length = 32)
    private String brand;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private TaskStatus status;

    @Column(name = "payload_json", nullable = false, columnDefinition = "json")
    private String payloadJson;

    @Lob
    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "queued_at")
    private Instant queuedAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "ap_acked_at")
    private Instant apAckedAt;

    @Column(name = "esl_reported_at")
    private Instant eslReportedAt;

    @Column(name = "failed_at")
    private Instant failedAt;

    @Column(name = "timeout_at")
    private Instant timeoutAt;

    @Column(name = "last_retried_at")
    private Instant lastRetriedAt;

    @Column(name = "last_status_event_at")
    private Instant lastStatusEventAt;

    @Column(name = "last_status_stage", length = 64)
    private String lastStatusStage;

    @Column(name = "last_status_topic", length = 255)
    private String lastStatusTopic;

    @Lob
    @Column(name = "last_status_message", columnDefinition = "text")
    private String lastStatusMessage;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public CommandTask(UUID taskUuid, TaskMessageType messageType, String brand, String payloadJson) {
        this.taskUuid = taskUuid;
        this.messageType = messageType;
        this.brand = brand;
        this.payloadJson = payloadJson;
        this.status = TaskStatus.CREATED;
        this.retryCount = 0;
    }

    public void markQueued() {
        this.status = TaskStatus.QUEUED;
        this.errorMessage = null;
        this.queuedAt = Instant.now();
        this.failedAt = null;
        this.timeoutAt = null;
    }

    public void markFailed(String errorMessage) {
        this.status = TaskStatus.FAILED;
        this.errorMessage = errorMessage;
        this.failedAt = Instant.now();
    }

    public void markRetryAttempt() {
        this.retryCount++;
        this.lastRetriedAt = Instant.now();
        this.status = TaskStatus.CREATED;
        this.errorMessage = null;
        this.failedAt = null;
        this.timeoutAt = null;
    }

    public boolean applyExternalStatus(
            TaskStatus nextStatus,
            Instant occurredAt,
            String stage,
            String topic,
            String message,
            String errorMessage
    ) {
        Instant eventTime = occurredAt == null ? Instant.now() : occurredAt;
        if (nextStatus == null || progressRank(nextStatus, stage) < progressRank(this.status, this.lastStatusStage)) {
            return false;
        }

        this.lastStatusEventAt = eventTime;
        this.lastStatusStage = stage;
        this.lastStatusTopic = topic;
        this.lastStatusMessage = message;

        this.status = nextStatus;
        switch (nextStatus) {
            case PUBLISHED -> {
                if (this.publishedAt == null) {
                    this.publishedAt = eventTime;
                }
                this.errorMessage = null;
            }
            case AP_ACKED -> {
                if (this.apAckedAt == null) {
                    this.apAckedAt = eventTime;
                }
                this.errorMessage = null;
            }
            case ESL_REPORTED, SUCCESS -> {
                if (this.eslReportedAt == null) {
                    this.eslReportedAt = eventTime;
                }
                this.errorMessage = null;
            }
            case FAILED -> {
                if (this.failedAt == null) {
                    this.failedAt = eventTime;
                }
                this.errorMessage = errorMessage;
            }
            case TIMEOUT -> {
                if (this.timeoutAt == null) {
                    this.timeoutAt = eventTime;
                }
                this.errorMessage = errorMessage;
            }
            default -> {
            }
        }
        return true;
    }

    private int progressRank(TaskStatus taskStatus, String stage) {
        int stageRank = stageRank(stage);
        return stageRank >= 0 ? stageRank : statusRank(taskStatus);
    }

    private int stageRank(String stage) {
        if (stage == null || stage.isBlank()) {
            return -1;
        }
        return switch (stage) {
            case "CONSUMED", "QUEUED" -> 10;
            case "MQTT_PUBLISHED", "PUBLISHED" -> 20;
            case "AP_ACK", "AP_ACKED" -> 30;
            case "ESL_REPORTED" -> 40;
            case "FAILED" -> 90;
            case "TIMEOUT", "PRODUCER_STALE_TIMEOUT" -> 100;
            default -> -1;
        };
    }

    private int statusRank(TaskStatus taskStatus) {
        return switch (taskStatus) {
            case CREATED -> 0;
            case QUEUED -> 10;
            case PUBLISHED -> 20;
            case AP_ACKED -> 30;
            case ESL_REPORTED -> 40;
            case SUCCESS -> 50;
            case FAILED -> 90;
            case TIMEOUT -> 100;
        };
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
