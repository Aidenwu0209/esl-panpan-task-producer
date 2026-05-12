package com.aidenwu.eslpanpan.taskproducer.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record TagUpdateRequest(
        @NotNull UUID taskUuid,
        @NotBlank String shopCode,
        @NotBlank String apCode,
        @NotBlank String tagId,
        @NotBlank String templateName,
        @NotBlank String screenCode,
        @NotNull Integer modelDecimal,
        @NotNull Integer forceRefresh,
        @NotNull @Valid ProductPayload product,
        Long vendorTaskId
) {
}
