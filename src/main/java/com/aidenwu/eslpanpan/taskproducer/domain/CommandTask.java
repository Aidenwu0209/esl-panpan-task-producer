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

    @Column(name = "last_retried_at")
    private Instant lastRetriedAt;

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
    }

    public void markFailed(String errorMessage) {
        this.status = TaskStatus.FAILED;
        this.errorMessage = errorMessage;
    }

    public void markRetryAttempt() {
        this.retryCount++;
        this.lastRetriedAt = Instant.now();
        this.status = TaskStatus.CREATED;
        this.errorMessage = null;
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
