package com.aidenwu.eslpanpan.taskproducer.api;

import com.aidenwu.eslpanpan.taskproducer.api.dto.TaskResponse;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskMessageType;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskStatus;
import com.aidenwu.eslpanpan.taskproducer.service.CommandTaskService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final CommandTaskService commandTaskService;
    private final ObjectMapper objectMapper;

    @GetMapping("/{taskUuid}")
    public ResponseEntity<TaskResponse> getTask(@PathVariable UUID taskUuid) {
        return ResponseEntity.ok(TaskResponse.from(commandTaskService.getTask(taskUuid), objectMapper));
    }

    @GetMapping
    public ResponseEntity<Page<TaskResponse>> listTasks(
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskMessageType messageType,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Page<TaskResponse> response = commandTaskService.listTasks(status, messageType, pageable)
                .map(task -> TaskResponse.from(task, objectMapper));
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{taskUuid}/retry")
    public ResponseEntity<TaskResponse> retry(@PathVariable UUID taskUuid) {
        return ResponseEntity.accepted().body(TaskResponse.from(commandTaskService.retry(taskUuid), objectMapper));
    }
}
