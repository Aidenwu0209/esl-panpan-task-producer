package com.aidenwu.eslpanpan.taskproducer.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ApTimeSyncRequest(
        @NotNull UUID taskUuid,
        @NotBlank String apCode
) {
}
