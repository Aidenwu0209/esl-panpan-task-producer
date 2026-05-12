package com.aidenwu.eslpanpan.taskproducer.api;

import com.aidenwu.eslpanpan.taskproducer.api.dto.ApBindShopRequest;
import com.aidenwu.eslpanpan.taskproducer.api.dto.ApTimeSyncRequest;
import com.aidenwu.eslpanpan.taskproducer.api.dto.FontPublishRequest;
import com.aidenwu.eslpanpan.taskproducer.api.dto.TagUpdateRequest;
import com.aidenwu.eslpanpan.taskproducer.api.dto.TaskResponse;
import com.aidenwu.eslpanpan.taskproducer.api.dto.TemplatePublishRequest;
import com.aidenwu.eslpanpan.taskproducer.domain.CommandTask;
import com.aidenwu.eslpanpan.taskproducer.domain.TaskMessageType;
import com.aidenwu.eslpanpan.taskproducer.service.CommandTaskService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/panpan")
@RequiredArgsConstructor
public class PanPanTaskController {

    private final CommandTaskService commandTaskService;
    private final ObjectMapper objectMapper;

    @PostMapping("/ap/bind-shop")
    public ResponseEntity<TaskResponse> bindShop(@Valid @RequestBody ApBindShopRequest request) {
        return create(TaskMessageType.AP_BIND_SHOP, request.taskUuid(), request);
    }

    @PostMapping("/ap/time-sync")
    public ResponseEntity<TaskResponse> timeSync(@Valid @RequestBody ApTimeSyncRequest request) {
        return create(TaskMessageType.AP_TIME_SYNC, request.taskUuid(), request);
    }

    @PostMapping("/templates/publish")
    public ResponseEntity<TaskResponse> publishTemplate(@Valid @RequestBody TemplatePublishRequest request) {
        return create(TaskMessageType.TEMPLATE_PUBLISH, request.taskUuid(), request);
    }

    @PostMapping("/fonts/publish")
    public ResponseEntity<TaskResponse> publishFont(@Valid @RequestBody FontPublishRequest request) {
        return create(TaskMessageType.FONT_PUBLISH, request.taskUuid(), request);
    }

    @PostMapping("/tags/update")
    public ResponseEntity<TaskResponse> updateTag(@Valid @RequestBody TagUpdateRequest request) {
        return create(TaskMessageType.TAG_UPDATE, request.taskUuid(), request);
    }

    private ResponseEntity<TaskResponse> create(TaskMessageType messageType, java.util.UUID taskUuid, Object request) {
        CommandTask task = commandTaskService.createTask(messageType, taskUuid, request);
        return ResponseEntity.accepted().body(TaskResponse.from(task, objectMapper));
    }
}
