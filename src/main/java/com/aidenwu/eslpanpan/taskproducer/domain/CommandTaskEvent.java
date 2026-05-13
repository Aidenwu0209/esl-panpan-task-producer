package com.aidenwu.eslpanpan.taskproducer.domain;

import com.aidenwu.eslpanpan.taskproducer.status.TaskStatusEvent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "command_task_event",
        uniqueConstraints = @UniqueConstraint(name = "uk_command_task_event_event_id", columnNames = "event_id")
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommandTaskEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 36, updatable = false)
    @JdbcTypeCode(SqlTypes.CHAR)
    private UUID eventId;

    @Column(name = "task_uuid", nullable = false, length = 36, updatable = false)
    @JdbcTypeCode(SqlTypes.CHAR)
    private UUID taskUuid;

    @Enumerated(EnumType.STRING)
    @Column(name = "message_type", length = 64)
    private TaskMessageType messageType;

    @Column(name = "stage", length = 64)
    private String stage;

    @Column(name = "source", length = 64)
    private String source;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_from", length = 32)
    private TaskStatus statusFrom;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_to", length = 32)
    private TaskStatus statusTo;

    @Column(name = "applied", nullable = false)
    private boolean applied;

    @Column(name = "topic", length = 255)
    private String topic;

    @Lob
    @Column(name = "message", columnDefinition = "text")
    private String message;

    @Lob
    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    private CommandTaskEvent(TaskStatusEvent event, TaskStatus statusFrom, TaskStatus statusTo, boolean applied) {
        this.eventId = event.eventId();
        this.taskUuid = event.taskUuid();
        this.messageType = event.messageType();
        this.stage = event.stage();
        this.source = event.source();
        this.statusFrom = statusFrom;
        this.statusTo = statusTo;
        this.applied = applied;
        this.topic = event.topic();
        this.message = event.message();
        this.errorMessage = event.errorMessage();
        this.occurredAt = event.occurredAt() == null ? Instant.now() : event.occurredAt();
    }

    public static CommandTaskEvent from(TaskStatusEvent event, TaskStatus statusFrom, TaskStatus statusTo, boolean applied) {
        return new CommandTaskEvent(event, statusFrom, statusTo, applied);
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }
}
