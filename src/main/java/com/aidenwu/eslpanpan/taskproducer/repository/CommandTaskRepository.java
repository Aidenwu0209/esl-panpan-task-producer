package com.aidenwu.eslpanpan.taskproducer.repository;

import com.aidenwu.eslpanpan.taskproducer.domain.CommandTask;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskMessageType;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommandTaskRepository extends JpaRepository<CommandTask, Long> {

    Optional<CommandTask> findByTaskUuid(UUID taskUuid);

    boolean existsByTaskUuid(UUID taskUuid);

    Page<CommandTask> findAllByStatus(TaskStatus status, Pageable pageable);

    Page<CommandTask> findAllByMessageType(TaskMessageType messageType, Pageable pageable);

    Page<CommandTask> findAllByStatusAndMessageType(TaskStatus status, TaskMessageType messageType, Pageable pageable);

    List<CommandTask> findByStatusInAndUpdatedAtBeforeOrderByUpdatedAtAsc(
            Collection<TaskStatus> statuses,
            Instant updatedAt,
            Pageable pageable
    );
}
