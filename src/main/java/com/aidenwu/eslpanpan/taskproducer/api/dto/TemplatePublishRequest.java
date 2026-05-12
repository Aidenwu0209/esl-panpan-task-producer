package com.aidenwu.eslpanpan.taskproducer.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record TemplatePublishRequest(
        @NotNull UUID taskUuid,
        @NotBlank String shopCode,
        @NotBlank String templateName,
        @NotBlank String screenCode,
        @NotBlank String fileName,
        @NotBlank String fileMd5,
        @NotBlank String downloadUrl,
        String tenantId
) {
}
