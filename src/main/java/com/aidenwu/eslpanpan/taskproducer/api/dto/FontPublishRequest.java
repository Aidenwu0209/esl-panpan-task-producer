package com.aidenwu.eslpanpan.taskproducer.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record FontPublishRequest(
        @NotNull UUID taskUuid,
        @NotBlank String shopCode,
        @NotBlank String fontName,
        @NotBlank String fontMd5,
        @NotBlank String downloadUrl
) {
}
