package com.aidenwu.eslpanpan.taskproducer.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ApBindShopRequest(
        @NotNull UUID taskUuid,
        @NotBlank String apCode,
        @NotBlank String shopCode,
        @NotNull Long shopId,
        @NotNull Integer shopNo
) {
}
