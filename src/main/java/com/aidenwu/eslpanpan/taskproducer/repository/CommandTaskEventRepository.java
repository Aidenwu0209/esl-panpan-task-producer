package com.aidenwu.eslpanpan.taskproducer.repository;

import com.aidenwu.eslpanpan.taskproducer.domain.CommandTaskEvent;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommandTaskEventRepository extends JpaRepository<CommandTaskEvent, Long> {

    boolean existsByEventId(UUID eventId);
}
