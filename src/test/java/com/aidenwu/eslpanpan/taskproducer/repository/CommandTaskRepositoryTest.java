package com.aidenwu.eslpanpan.taskproducer.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.aidenwu.eslpanpan.taskproducer.AbstractContainerTest;
import com.aidenwu.eslpanpan.taskproducer.domain.CommandTask;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskMessageType;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskStatus;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class CommandTaskRepositoryTest extends AbstractContainerTest {

    @Autowired
    private CommandTaskRepository commandTaskRepository;

    @BeforeEach
    void clean() {
        commandTaskRepository.deleteAll();
    }

    @Test
    void savesFindsAndFiltersCommandTask() {
        UUID taskUuid = UUID.randomUUID();
        CommandTask task = new CommandTask(
                taskUuid,
                TaskMessageType.TAG_UPDATE,
                "PANPAN",
                "{\"taskUuid\":\"" + taskUuid + "\",\"messageType\":\"TAG_UPDATE\",\"brand\":\"PANPAN\"}"
        );
        task.markQueued();

        commandTaskRepository.saveAndFlush(task);

        assertThat(commandTaskRepository.existsByTaskUuid(taskUuid)).isTrue();
        assertThat(commandTaskRepository.findByTaskUuid(taskUuid))
                .isPresent()
                .get()
                .extracting(CommandTask::getStatus)
                .isEqualTo(TaskStatus.QUEUED);
        assertThat(commandTaskRepository.findAllByStatus(TaskStatus.QUEUED, PageRequest.of(0, 10)))
                .hasSize(1);
        assertThat(commandTaskRepository.findAllByMessageType(TaskMessageType.TAG_UPDATE, PageRequest.of(0, 10)))
                .hasSize(1);
        assertThat(commandTaskRepository.findAllByStatusAndMessageType(
                TaskStatus.QUEUED,
                TaskMessageType.TAG_UPDATE,
                PageRequest.of(0, 10)
        )).hasSize(1);
    }
}
